package com.ruchdir.muslimauto.car

import android.media.MediaDescription
import android.media.browse.MediaBrowser
import android.os.Bundle
import android.os.Process
import android.service.media.MediaBrowserService
import com.ruchdir.muslimauto.home.AyahQuery
import com.ruchdir.muslimauto.home.CarAudioFocusManager
import com.ruchdir.muslimauto.home.FavoritesPlayer
import com.ruchdir.muslimauto.home.QuranRepository
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.DashBridgeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Muslim Auto as a media app on Android Auto, the small card beside a map: it lists what was recently
 * played, the favourite Ayahs and the 114 Surahs, and hands over the playback session, so the
 * card's and the steering wheel's buttons control the Qur'an.
 */
class MuslimAutoMediaService : MediaBrowserService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        val app = applicationContext
        QuranSurahRepository.initialize(app)
        val requests = object : CarAudioFocusManager.MediaRequests {
            override fun play() = QuranSurahRepository.togglePauseResume(app)
            override fun next() = QuranSurahRepository.playNextSurah(app)
            override fun previous() = QuranSurahRepository.playPreviousSurah(app)

            override fun playFromId(mediaId: String) = playItem(mediaId)

            override fun playFromSearch(query: String) {
                val asked = AyahQuery.parse(query)
                val number = asked?.surah ?: SurahNameMatcher.find(query)
                if (asked?.ayah != null) {
                    QuranSurahRepository.playFromAyah(app, asked.surah, asked.ayah)
                } else if (number != null) {
                    QuranSurahRepository.playOrToggleSurah(app, number)
                } else if (SurahNameMatcher.spokenName(query).isEmpty()) {
                    play()
                }
            }
        }
        CarAudioFocusManager.attachBrowser(app, requests)?.let { sessionToken = it.sessionToken }
        // The lists change as things are listened to and hearted.
        scope.launch {
            QuranSurahRepository.state.map { state -> state.recents.map { it.surahNumber } }
                .distinctUntilChanged().drop(1).collect { notifyChildrenChanged(RECENT_ID) }
        }
        scope.launch {
            QuranRepository.state.map { it.bookmarks }.distinctUntilChanged().drop(1)
                .collect { notifyChildrenChanged(FAVORITES_ID) }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        CarAudioFocusManager.detachBrowser()
        super.onDestroy()
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        // The framework has already checked that the package belongs to the calling uid.
        val allowed = clientUid == Process.myUid() || clientUid == Process.SYSTEM_UID ||
            clientPackageName in TRUSTED_CLIENTS
        return if (allowed) BrowserRoot(ROOT_ID, null) else null
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowser.MediaItem>>) {
        result.sendResult(children(parentId).toMutableList())
    }

    internal fun children(parentId: String): List<MediaBrowser.MediaItem> {
        val thai = DashBridgeController.uiState.value.language == AppLanguage.TH
        return when (parentId) {
            ROOT_ID -> listOf(
                folder(RECENT_ID, if (thai) "ฟังล่าสุด" else "Recent"),
                folder(FAVORITES_ID, if (thai) "อายะฮ์ที่ชอบ" else "Favourites"),
                folder(SURAHS_ID, if (thai) "ซูเราะฮ์" else "Surahs")
            )
            RECENT_ID -> QuranSurahRepository.state.value.recents.map { recent ->
                val name = QuranSurahUiState.BUILTIN_SURAHS[recent.surahNumber - 1].nameSimple
                val title = "${recent.surahNumber}. $name"
                item(RECENT_PREFIX + recent.surahNumber, title, recent.positionLabel)
            }
            FAVORITES_ID -> QuranRepository.favorites(applicationContext).map { ayah ->
                val title = "${ayah.surahNameEn} ${ayah.verseKey}"
                val meaning = if (thai) ayah.translationTh.ifBlank { ayah.translationEn } else ayah.translationEn
                item(FAVORITE_PREFIX + ayah.verseKey, title, meaning)
            }
            SURAHS_ID -> QuranSurahUiState.BUILTIN_SURAHS.map { surah ->
                item(SURAH_PREFIX + surah.number, "${surah.number}. ${surah.nameSimple}", surah.nameArabic)
            }
            else -> emptyList()
        }
    }

    private fun playItem(mediaId: String) {
        val app = applicationContext
        when {
            mediaId.startsWith(SURAH_PREFIX) -> {
                val number = mediaId.removePrefix(SURAH_PREFIX).toIntOrNull() ?: return
                if (number in 1..114) QuranSurahRepository.playOrToggleSurah(app, number)
            }
            mediaId.startsWith(RECENT_PREFIX) -> {
                val number = mediaId.removePrefix(RECENT_PREFIX).toIntOrNull()
                val recent = QuranSurahRepository.state.value.recents.firstOrNull { it.surahNumber == number }
                if (recent != null) QuranSurahRepository.resumeRecent(app, recent)
            }
            mediaId.startsWith(FAVORITE_PREFIX) -> {
                val key = mediaId.removePrefix(FAVORITE_PREFIX)
                val list = QuranRepository.favorites(app)
                val at = list.indexOfFirst { it.verseKey == key }
                val playing = FavoritesPlayer.state.value
                // Choosing the Ayah already being recited must not pause it.
                if (at >= 0 && !(playing.verseKey == key && playing.isPlaying)) FavoritesPlayer.play(app, list, at)
            }
        }
    }

    private fun folder(id: String, title: String) = MediaBrowser.MediaItem(
        MediaDescription.Builder().setMediaId(id).setTitle(title).build(),
        MediaBrowser.MediaItem.FLAG_BROWSABLE
    )

    // No pictures on the rows: a hundred bitmaps would be too much to send across at once.
    private fun item(id: String, title: String, subtitle: String) = MediaBrowser.MediaItem(
        MediaDescription.Builder().setMediaId(id).setTitle(title).setSubtitle(subtitle).build(),
        MediaBrowser.MediaItem.FLAG_PLAYABLE
    )

    internal companion object {
        const val ROOT_ID = "root"
        const val RECENT_ID = "recent"
        const val FAVORITES_ID = "favorites"
        const val SURAHS_ID = "surahs"
        private const val SURAH_PREFIX = "surah:"
        private const val RECENT_PREFIX = "recent:"
        private const val FAVORITE_PREFIX = "favorite:"
        private val TRUSTED_CLIENTS = setOf(
            "com.google.android.projection.gearhead",
            "com.google.android.googlequicksearchbox",
            "com.google.android.carassistant",
            "com.android.systemui",
            "com.android.bluetooth"
        )
    }
}
