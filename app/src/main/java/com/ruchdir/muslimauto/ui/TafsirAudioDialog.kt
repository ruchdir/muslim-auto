package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ruchdir.muslimauto.home.TafsirAudioState
import com.ruchdir.muslimauto.home.TafsirAudioStore
import com.ruchdir.muslimauto.home.TafsirRepository

/** Where the recorded readings come from: the token once, then they download by themselves. */
@Composable
internal fun TafsirAudioDialog(audio: TafsirAudioState, offline: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    var repo by remember(audio.repo) { mutableStateOf(audio.repo) }
    var typed by remember { mutableStateOf("") }
    val folderUrl = TafsirAudioStore.folderPage(audio.repo)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("เสียงอ่านตัฟซีร") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = { TafsirRepository.downloadOffline(context) }) {
                    Text("โหลดทั้งหมดไว้ฟังออฟไลน์")
                }
                offline?.let { Text(it) }
                if (audio.hasToken) {
                    Text(
                        "ใน GitHub มี ${audio.available.size} ซูเราะฮ์ โหลดลงเครื่องแล้ว ${audio.downloaded.size} " +
                            "ซูเราะฮ์ที่มีเสียงจะโหลดและเล่นให้เองเมื่อกดฟัง"
                    )
                    audio.downloading?.let { Text("กำลังโหลดซูเราะฮ์ $it…") }
                    TextButton(onClick = { TafsirAudioStore.refreshInBackground(context, force = true) }) {
                        Text("ตรวจหาไฟล์ใหม่")
                    }
                    TextButton(onClick = { TafsirAudioStore.forgetToken(context) }) { Text("ลบโทเคน") }
                } else {
                    Text(
                        "ระบุ GitHub repo (เช่น owner/repo) ที่มีไฟล์ tts/audio/NNN.mp3 และสร้างโทเคนแบบ " +
                            "fine-grained ที่ให้สิทธิ์ Contents แบบ Read-only"
                    )
                    TextButton(onClick = { links.openUri(TafsirAudioStore.TOKEN_PAGE) }) { Text("สร้างโทเคน") }
                    OutlinedTextField(
                        value = repo,
                        onValueChange = { repo = it },
                        label = { Text("GitHub repo (owner/repo)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text("โทเคน") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                audio.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                folderUrl?.let { url ->
                    TextButton(onClick = { links.openUri(url) }) { Text("เปิดไฟล์เสียงบน GitHub") }
                }
            }
        },
        confirmButton = {
            if (!audio.hasToken) {
                TextButton(
                    enabled = TafsirAudioStore.isValidRepo(repo) && typed.isNotBlank(),
                    onClick = {
                        TafsirAudioStore.setToken(context, typed, repo)
                        typed = ""
                    }
                ) { Text("บันทึก") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ปิด") } }
    )
}
