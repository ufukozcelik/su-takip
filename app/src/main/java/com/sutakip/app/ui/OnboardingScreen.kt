package com.sutakip.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sutakip.app.data.GoalCalculator
import com.sutakip.app.data.Repo
import com.sutakip.app.data.formatMinute
import com.sutakip.app.notify.Scheduler

private const val STEPS = 6

@Composable
fun OnboardingScreen() {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(Repo.name) }
    var weight by rememberSaveable { mutableStateOf(if (Repo.weightKg > 0) Repo.weightKg.toString() else "") }
    var age by rememberSaveable { mutableStateOf(if (Repo.age > 0) Repo.age.toString() else "") }
    var activity by rememberSaveable { mutableIntStateOf(Repo.activity) }
    var hot by rememberSaveable { mutableStateOf(Repo.hotClimate) }
    var wake by rememberSaveable { mutableIntStateOf(Repo.wakeMin) }
    var sleep by rememberSaveable { mutableIntStateOf(Repo.sleepMin) }
    var interval by rememberSaveable { mutableIntStateOf(Repo.intervalMin) }

    val w = weight.toIntOrNull()
    val a = age.toIntOrNull()
    val goal = GoalCalculator.calculate(w ?: 70, a ?: 30, activity, hot)

    fun finish() {
        Repo.name = name.trim()
        Repo.weightKg = w ?: 70
        Repo.age = a ?: 30
        Repo.activity = activity
        Repo.hotClimate = hot
        Repo.wakeMin = wake
        Repo.sleepMin = sleep
        Repo.intervalMin = interval
        Repo.goalMl = goal
        Repo.remindersOn = true
        Repo.onboarded = true
        Scheduler.rescheduleAll(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        finish()
    }

    val canGoNext = when (step) {
        0 -> name.isNotBlank()
        1 -> w != null && w in 25..250 && a != null && a in 8..110
        else -> true
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(24.dp)
        ) {
            LinearProgressIndicator(progress = { (step + 1f) / STEPS }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(32.dp))

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (step) {
                    0 -> {
                        Title("Hoş geldin! 💧", "Sana nasıl hitap edelim?")
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(30) },
                            label = { Text("Adın / kullanıcı adın") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "Üyelik yok, şifre yok. Bilgilerin sadece bu telefonda saklanır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    1 -> {
                        Title("Memnun oldum ${name.trim()}!", "Sana uygun su miktarını hesaplayabilmem için kilonu ve yaşını öğrenebilir miyim?")
                        OutlinedTextField(
                            value = weight,
                            onValueChange = { weight = it.filter(Char::isDigit).take(3) },
                            label = { Text("Kilo (kg)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = age,
                            onValueChange = { age = it.filter(Char::isDigit).take(3) },
                            label = { Text("Yaş") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    2 -> {
                        Title("Ne kadar hareketlisin?", "Gün içindeki fiziksel aktiviteni düşün.")
                        OptionCard("🪑  Az hareketli", "Çoğunlukla masa başı, az yürüyüş", activity == 0) { activity = 0 }
                        OptionCard("🚶  Orta", "Günde 30-60 dk yürüyüş / egzersiz", activity == 1) { activity = 1 }
                        OptionCard("🏃  Çok aktif", "Günde 1 saatten fazla spor ya da bedensel iş", activity == 2) { activity = 2 }
                    }
                    3 -> {
                        Title("Hava ve terleme", "Sıcak bir yerde mi yaşıyorsun ya da gün içinde çok terler misin?")
                        OptionCard("☀️  Evet", "Sıcak iklim, yaz ayları veya çok terleme", hot) { hot = true }
                        OptionCard("🌤️  Hayır", "Ilıman / serin ortam", !hot) { hot = false }
                    }
                    4 -> {
                        Title("Günlük düzenin", "Sadece uyanık olduğun saatlerde hatırlatma gönderirim.")
                        TimeRow("Uyanma saati", wake) { showTimePicker(context, wake) { wake = it } }
                        TimeRow("Uyku saati", sleep) { showTimePicker(context, sleep) { sleep = it } }
                        Text("Ne sıklıkla hatırlatayım?", style = MaterialTheme.typography.titleMedium)
                        ChipChoice(intervalOptions, interval) { interval = it }
                    }
                    else -> {
                        Title("Hazırsın, ${name.trim()}! 🎉", null)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("Günde içmen gereken su", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "%.1f litre".format(goal / 1000f),
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text("$goal ml  ≈  ${(goal + 125) / 250} bardak (250 ml)")
                            }
                        }
                        Text(
                            "Uyanık olduğun ${formatMinute(wake)} – ${formatMinute(sleep)} saatleri arasında " +
                                "${intervalOptions.firstOrNull { it.first == interval }?.second ?: "$interval dk"} arayla " +
                                "sana su içmeni hatırlatacağım. Hedefine ulaştığın gün rahatsız etmem.",
                        )
                        Text(
                            "İstersen İlaçlar sekmesinden ilaçlarını ekleyip onlar için de hatırlatma alabilirsin. 💊",
                        )
                        Text(
                            "Not: Bu genel bir tahmindir, tıbbi tavsiye değildir. Böbrek veya kalp rahatsızlığın varsa doktoruna danış.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) {
                    OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f)) { Text("Geri") }
                }
                Button(
                    onClick = {
                        if (step < STEPS - 1) {
                            step++
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            finish()
                        }
                    },
                    enabled = canGoNext,
                    modifier = Modifier.weight(1f),
                ) { Text(if (step < STEPS - 1) "İleri" else "Başlayalım") }
            }
        }
    }
}

@Composable
private fun Title(title: String, subtitle: String?) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    if (subtitle != null) {
        Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OptionCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}

@Composable
fun TimeRow(label: String, minute: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onClick) {
            Text(formatMinute(minute), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}
