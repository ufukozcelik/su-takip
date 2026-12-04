package com.sutakip.app.ui

import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sutakip.app.data.GoalCalculator
import com.sutakip.app.data.Repo
import com.sutakip.app.notify.Notifications
import com.sutakip.app.notify.Scheduler

@Composable
fun SettingsScreen(padding: PaddingValues) {
    val context = LocalContext.current
    val tick by Repo.changes.collectAsState()
    var goal by remember(tick) { mutableFloatStateOf(Repo.goalMl.toFloat()) }
    var editName by remember { mutableStateOf(false) }
    var notifOk by remember { mutableStateOf(Notifications.enabled(context)) }
    var exactOk by remember { mutableStateOf(Scheduler.canExact(context)) }
    var fullScreenOk by remember { mutableStateOf(Notifications.canFullScreen(context)) }
    LifecycleResumeEffect(Unit) {
        fullScreenOk = Notifications.canFullScreen(context)
        notifOk = Notifications.enabled(context)
        exactOk = Scheduler.canExact(context)
        onPauseOrDispose { }
    }
    val recommended = GoalCalculator.calculate(Repo.weightKg, Repo.age, Repo.activity, Repo.hotClimate)

    fun reschedule() = Scheduler.scheduleWater(context)

    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ayarlar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Section("Profil") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Repo.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${Repo.weightKg} kg · ${Repo.age} yaş",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { editName = true }) { Text("Adı değiştir") }
            }
            OutlinedButton(onClick = { Repo.onboarded = false }, modifier = Modifier.fillMaxWidth()) {
                Text("Soruları yeniden yanıtla")
            }
        }

        Section("Günlük hedef") {
            Text("${goal.toInt()} ml", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Slider(
                value = goal,
                onValueChange = { goal = (it / 50).toInt() * 50f },
                onValueChangeFinished = { Repo.goalMl = goal.toInt() },
                valueRange = 1000f..5000f,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Sana önerilen: $recommended ml",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (goal.toInt() != recommended) {
                    TextButton(onClick = { Repo.goalMl = recommended }) { Text("Önerilene dön") }
                }
            }
            Text("Bardak boyu (bildirimdeki \"içtim\" butonu)", style = MaterialTheme.typography.labelLarge)
            ChipChoice(listOf(200 to "200 ml", 250 to "250 ml", 300 to "300 ml", 330 to "330 ml", 500 to "500 ml"), Repo.cupMl) {
                Repo.cupMl = it
            }
        }

        Section("Su hatırlatmaları") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Hatırlatmalar açık", modifier = Modifier.weight(1f))
                Switch(checked = Repo.remindersOn, onCheckedChange = { Repo.remindersOn = it; reschedule() })
            }
            Text("Sıklık", style = MaterialTheme.typography.labelLarge)
            ChipChoice(intervalOptions, Repo.intervalMin) { Repo.intervalMin = it; reschedule() }
            TimeRow("Uyanma saati", Repo.wakeMin) {
                showTimePicker(context, Repo.wakeMin) { Repo.wakeMin = it; reschedule() }
            }
            TimeRow("Uyku saati", Repo.sleepMin) {
                showTimePicker(context, Repo.sleepMin) { Repo.sleepMin = it; reschedule() }
            }
            Text(
                "Hedefine ulaştığında veya son 20 dakikada su içtiysen hatırlatma gönderilmez.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { Notifications.showWater(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("💧 Deneme su bildirimi gönder")
            }
        }

        Section("İlaç alarm sesi") {
            AlarmSoundPicker()
        }

        Section("İzinler") {
            PermissionRow("Bildirimler", notifOk) { openNotificationSettings(context) }
            PermissionRow("Tam zamanlı alarmlar", exactOk) { openExactAlarmSettings(context) }
            PermissionRow("Kilit ekranında ilaç alarmı", fullScreenOk) { openFullScreenSettings(context) }
            Text(
                "Bazı telefonlarda (Xiaomi, Huawei, Samsung vb.) pil tasarrufu bildirimleri geciktirebilir. " +
                    "Sorun yaşarsan telefon ayarlarından bu uygulama için pil kısıtlamasını kaldır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            "Su Takip · Verilerin yalnızca bu cihazda saklanır. Önerilen miktar genel bir tahmindir, tıbbi tavsiye değildir.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (editName) {
        var text by remember { mutableStateOf(Repo.name) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text("Adın") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it.take(30) }, singleLine = true)
            },
            confirmButton = {
                TextButton(
                    onClick = { Repo.name = text.trim(); editName = false },
                    enabled = text.isNotBlank(),
                ) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun PermissionRow(label: String, ok: Boolean, onFix: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text((if (ok) "✅ " else "⚠️ ") + label, modifier = Modifier.weight(1f))
        if (!ok) Button(onClick = onFix) { Text("Aç") }
    }
}

@Composable
private fun AlarmSoundPicker() {
    val context = LocalContext.current
    val tick by Repo.changes.collectAsState()
    val selected = remember(tick) { Repo.medSound }
    val customUri = remember(tick) { Repo.medSoundCustom }
    var playing by remember { mutableStateOf<Ringtone?>(null) }
    DisposableEffect(Unit) { onDispose { playing?.stop() } }

    fun preview(uri: Uri) {
        playing?.stop()
        playing = RingtoneManager.getRingtone(context, uri)?.apply {
            audioAttributes = Notifications.alarmAudioAttributes
            play()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        if (uri != null) Notifications.setMedSound(context, "custom", uri.toString())
    }

    fun openPicker() {
        playing?.stop()
        picker.launch(
            Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "İlaç alarm sesi")
                .apply { customUri?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) } }
        )
    }

    Notifications.alarmSounds.forEach { sound ->
        val isSelected = sound.key == selected
        val label = if (sound.key == "custom" && customUri != null) {
            val title = runCatching { RingtoneManager.getRingtone(context, Uri.parse(customUri))?.getTitle(context) }.getOrNull()
            "🎶 Telefondan: ${title ?: "seçilen ses"}"
        } else sound.label
        Row(
            Modifier
                .fillMaxWidth()
                .selectable(selected = isSelected) {
                    when {
                        sound.key == "custom" -> openPicker()
                        !isSelected -> {
                            Notifications.setMedSound(context, sound.key)
                            preview(Notifications.alarmSoundUri(context, sound.key))
                        }
                        else -> preview(Notifications.alarmSoundUri(context, sound.key))
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = isSelected, onClick = null)
            Text(label, modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp))
            if (sound.key != "custom" || customUri != null) {
                IconButton(onClick = { preview(Notifications.alarmSoundUri(context, sound.key, customUri)) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Dinle")
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Seçtiğin ses alarm sesi seviyesinde, sen \"Aldım\" diyene kadar tekrar tekrar çalar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { playing?.stop(); playing = null }) { Text("Durdur") }
    }
}
