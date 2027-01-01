package com.ruchdir.muslimauto.home

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A recording of one Surah's commentary as listed in the repository. */
data class TafsirRecording(val surah: Int, val sha: String, val size: Long)

data class TafsirAudioState(
    val repo: String = "",
    val hasToken: Boolean = false,
    /** What the repository holds. */
    val available: Map<Int, TafsirRecording> = emptyMap(),
    /** What is on this phone. */
    val downloaded: Set<Int> = emptySet(),
    val downloading: Int? = null,
    val message: String? = null
) {
    fun has(surah: Int): Boolean = surah in downloaded || (hasToken && surah in available)
}

/**
 * Recorded Tafsir readings, `tts/audio/NNN.mp3` in a user-configured GitHub repository.
 * They are fetched with a read-only token the user types in once; it stays encrypted on this
 * phone, and is neither built into the app nor part of a settings backup. A new or re-recorded
 * file is picked up from the listing by its git blob id.
 */
object TafsirAudioStore {

    const val TOKEN_PAGE = "https://github.com/settings/personal-access-tokens/new"

    private const val PREFS = "tafsir_audio"
    private const val KEY_REPO = "repo"
    private const val KEY_ALIAS = "muslimauto_tafsir_audio"
    private const val LIST_AGE_MS = 10 * 60 * 1000L
    private val NAME = Regex("""(\d{3})\.mp3""")
    private val REPO_SLUG = Regex("""[A-Za-z0-9._-]+/[A-Za-z0-9._-]+""")

    private val _state = MutableStateFlow(TafsirAudioState())
    val state: StateFlow<TafsirAudioState> = _state.asStateFlow()

    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private val downloads = Mutex()
    private var listedAt = 0L
    private var token: String? = null
    private var repo: String = ""

    private val defaultFetch: (url: String, token: String, raw: Boolean) -> InputStream = ::open

    /** Opens a GitHub API address. Tests put their own in place. */
    internal var fetch: (url: String, token: String, raw: Boolean) -> InputStream = defaultFetch

    fun isValidRepo(repoSlug: String): Boolean = normalizeRepo(repoSlug).isNotEmpty()

    fun folderPage(repoSlug: String = _state.value.repo): String? {
        val clean = normalizeRepo(repoSlug)
        return if (clean.isNotEmpty()) "https://github.com/$clean/tree/HEAD/tts/audio" else null
    }

    private fun normalizeRepo(raw: String): String {
        val trimmed = raw.trim().removePrefix("https://github.com/").removeSuffix(".git").trim('/')
        return if (REPO_SLUG.matches(trimmed)) trimmed else ""
    }

    private fun apiBase(): String = "https://api.github.com/repos/$repo/contents/tts/audio"

    fun initialize(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (token == null) token = readToken(app)
        if (repo.isEmpty()) repo = normalizeRepo(prefs.getString(KEY_REPO, "").orEmpty())
        val saved = prefs.getString("listing", null)
        val listing = saved?.let { runCatching { parseListing(it) }.getOrNull() }.orEmpty()
        _state.update {
            it.copy(repo = repo, hasToken = token != null, available = listing, downloaded = onDisk(app))
        }
    }

    /** Stores the repository and token and looks at the repository with them. */
    fun setToken(context: Context, value: String, repoSlug: String = repo) {
        val app = context.applicationContext
        val clean = value.trim()
        if (clean.isEmpty()) return
        val cleanRepo = normalizeRepo(repoSlug)
        if (cleanRepo.isNotEmpty()) {
            repo = cleanRepo
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_REPO, cleanRepo)
                .apply()
        }
        token = clean
        listedAt = 0
        val kept = runCatching { writeToken(app, clean) }.isSuccess
        _state.update {
            it.copy(
                repo = repo,
                hasToken = true,
                message = if (kept) null else "เก็บโทเคนลงเครื่องไม่ได้ ต้องกรอกใหม่หลังปิดแอป"
            )
        }
        scope.launch { refresh(app) }
    }

    fun forgetToken(context: Context) {
        token = null
        repo = ""
        listedAt = 0
        val app = context.applicationContext
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        _state.value = TafsirAudioState(downloaded = onDisk(app))
    }

    /** Asks the repository what it holds. The last answer is kept for when there is no network. */
    suspend fun refresh(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        val key = token ?: return
        if (repo.isEmpty() && fetch === defaultFetch) return
        if (!force && System.currentTimeMillis() - listedAt < LIST_AGE_MS) return
        val result = withContext(Dispatchers.IO) {
            runCatching { fetch(apiBase(), key, false).bufferedReader().use { it.readText() } }
                .mapCatching { it to parseListing(it) }
        }
        result.onSuccess { (json, listing) ->
            listedAt = System.currentTimeMillis()
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("listing", json).apply()
            _state.update { it.copy(available = listing, message = null) }
        }.onFailure { error ->
            _state.update { it.copy(message = explain(error)) }
        }
    }

    fun refreshInBackground(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        scope.launch { refresh(app, force) }
    }

    /** The recording of a Surah, downloading it when missing or re-recorded. Null when it cannot be had. */
    suspend fun file(context: Context, surah: Int): File? {
        val app = context.applicationContext
        return downloads.withLock {
            refresh(app)
            val target = fileFor(app, surah)
            val wanted = _state.value.available[surah]
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (target.isFile && (wanted == null || prefs.getString("sha_$surah", null) == wanted.sha)) {
                return@withLock target
            }
            val key = token
            if (wanted == null || key == null) return@withLock null
            _state.update { it.copy(downloading = surah, message = null) }
            val result = withContext(Dispatchers.IO) { runCatching { download(wanted, key, target) } }
            result.onSuccess { prefs.edit().putString("sha_$surah", wanted.sha).apply() }
            _state.update {
                it.copy(
                    downloading = null,
                    downloaded = onDisk(app),
                    message = result.exceptionOrNull()?.let(::explain)
                )
            }
            // An older recording is still better than none.
            target.takeIf { it.isFile }
        }
    }

    private fun download(recording: TafsirRecording, key: String, target: File) {
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        try {
            // Git names a file by the SHA-1 of "blob <length>\0<bytes>", which also proves it whole.
            val digest = MessageDigest.getInstance("SHA-1")
            digest.update("blob ${recording.size}\u0000".toByteArray())
            val url = "${apiBase()}/%03d.mp3".format(java.util.Locale.US, recording.surah)
            fetch(url, key, true).use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            check(sha == recording.sha) { "incomplete" }
            check(part.renameTo(target)) { "cannot save" }
        } finally {
            part.delete()
        }
    }

    internal fun parseListing(json: String): Map<Int, TafsirRecording> {
        val entries = JSONArray(json)
        return (0 until entries.length()).mapNotNull { index ->
            val entry: JSONObject = entries.getJSONObject(index)
            val surah = NAME.matchEntire(entry.optString("name"))?.groupValues?.get(1)?.toInt()
                ?: return@mapNotNull null
            surah to TafsirRecording(surah, entry.getString("sha"), entry.getLong("size"))
        }.toMap()
    }

    private fun explain(error: Throwable): String = when (error.message) {
        "401", "403" -> "GitHub ไม่รับโทเคนนี้ ตรวจสอบสิทธิ์และวันหมดอายุ"
        "404" -> "โทเคนนี้อ่าน repo ตัฟซีรไม่ได้"
        else -> "โหลดเสียงตัฟซีรไม่ได้ ตรวจสอบอินเทอร์เน็ต"
    }

    private fun open(url: String, key: String, raw: Boolean): InputStream {
        var address = URL(url)
        var authorize = true
        repeat(4) {
            val connection = address.openConnection() as HttpURLConnection
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "Muslim Auto")
            connection.setRequestProperty(
                "Accept",
                if (raw) "application/vnd.github.raw+json" else "application/vnd.github+json"
            )
            if (authorize) connection.setRequestProperty("Authorization", "Bearer $key")
            val code = connection.responseCode
            if (code in 300..399) {
                val next = URL(address, connection.getHeaderField("Location"))
                // The token goes to GitHub's API only.
                authorize = authorize && next.host == address.host
                address = next
                connection.disconnect()
            } else {
                check(code == 200) { code.toString() }
                return connection.inputStream
            }
        }
        error("too many redirects")
    }

    private fun folder(context: Context) = File(context.filesDir, "tafsir_audio")

    private fun fileFor(context: Context, surah: Int) =
        File(folder(context), "%03d.mp3".format(java.util.Locale.US, surah))

    private fun onDisk(context: Context): Set<Int> = folder(context).list().orEmpty()
        .mapNotNull { NAME.matchEntire(it)?.groupValues?.get(1)?.toInt() }.toSet()

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            generateKey()
        }
    }

    private fun writeToken(context: Context, value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val sealed = cipher.iv + cipher.doFinal(value.toByteArray())
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("token", Base64.encodeToString(sealed, Base64.NO_WRAP))
            .apply()
    }

    private fun readToken(context: Context): String? = runCatching {
        val sealed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("token", null)
            ?: return null
        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes, 0, 12))
        }
        String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }.getOrNull()

    /** Forgets everything held in memory, so that tests start clean. */
    internal fun resetForTest() {
        token = null
        repo = ""
        listedAt = 0
        fetch = defaultFetch
        _state.value = TafsirAudioState()
    }
}
