package com.sutakip.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sutakip.app.data.IntakeEntry
import com.sutakip.app.data.Repo
import com.sutakip.app.notify.Notifications
import com.sutakip.app.notify.Scheduler
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val TR: Locale = Locale.forLanguageTag("tr-TR")
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun MainScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("💧", fontSize = 20.sp) }, label = { Text("Su") },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Text("💊", fontSize = 20.sp) }, label = { Text("İlaçlar") },
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) }, label = { Text("Ayarlar") },
                )
            }
        }
    ) { padding ->
        when (tab) {
            0 -> TodayScreen(padding)
            1 -> MedicinesScreen(padding)
            else -> SettingsScreen(padding)
        }
    }
}

@Composable
fun TodayScreen(padding: PaddingValues) {
    val context = LocalContext.current
    val tick by Repo.changes.collectAsState()
    val today = LocalDate.now()
    val entries = remember(tick) { Repo.intake(today) }
    val total = entries.sumOf { it.ml }
    val goal = Repo.goalMl
    val week = remember(tick) { (6 downTo 0).map { today.minusDays(it.toLong()) }.map { it to Repo.total(it) } }
    var showCustom by remember { mutableStateOf(false) }

    fun add(ml: Int) {
        Repo.addIntake(ml)
        Scheduler.scheduleWater(context) // hatırlatma sayacını sıfırla
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text("Merhaba, ${Repo.name} 👋", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    today.format(DateTimeFormatter.ofPattern("d MMMM EEEE", TR)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { NotificationBanner() }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { WaterRing(total, goal) }
        }
        item {
            val remaining = goal - total
            Text(
                if (remaining > 0) "Hedefine $remaining ml kaldı (≈ ${(remaining + Repo.cupMl - 1) / Repo.cupMl} bardak)"
                else "🎉 Tebrikler! Bugünkü hedefine ulaştın.",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
        item { Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(150, 250, 330, 500).forEach { ml ->
                    FilledTonalButton(
                        onClick = { add(ml) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("+$ml", fontWeight = FontWeight.Bold)
                            Text("ml", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showCustom = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Farklı miktar ekle")
            }
        } }
        item {
            val next = Repo.nextWaterAt
            if (Repo.remindersOn && next > System.currentTimeMillis()) {
                val t = Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault())
                val day = if (t.toLocalDate() == today) "" else "yarın "
                Text(
                    "🔔 Sonraki hatırlatma: $day${t.format(timeFmt)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
        item { WeekChart(week, goal) }
        item { Text("Bugün içtiklerin", style = MaterialTheme.typography.titleMedium) }
        if (entries.isEmpty()) {
            item { Text("Henüz kayıt yok. İlk bardağını yukarıdan ekle!", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(entries.reversed(), key = { it.time }) { e -> IntakeRow(e) }
        }
    }

    if (showCustom) {
        CustomAmountDialog(onDismiss = { showCustom = false }, onAdd = { add(it); showCustom = false })
    }
}

@Composable
private fun IntakeRow(e: IntakeEntry) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("💧", fontSize = 18.sp)
            Spacer(Modifier.width(12.dp))
            Text("${e.ml} ml", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(Instant.ofEpochMilli(e.time).atZone(ZoneId.systemDefault()).format(timeFmt))
            IconButton(onClick = { Repo.removeIntake(e) }) {
                Icon(Icons.Filled.Delete, contentDescription = "Sil")
            }
        }
    }
}

@Composable
fun NotificationBanner() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(Notifications.enabled(context)) }
    LifecycleResumeEffect(Unit) {
        enabled = Notifications.enabled(context)
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        enabled = Notifications.enabled(context)
        if (!granted) openNotificationSettings(context)
    }
    if (enabled) return
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("🔕 Bildirimler kapalı", fontWeight = FontWeight.Bold)
            Text("Hatırlatma alabilmen için bildirim izni gerekiyor.")
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else openNotificationSettings(context)
            }) { Text("Bildirimlere izin ver") }
        }
    }
}

@Composable
private fun WaterRing(total: Int, goal: Int) {
    val progress = if (goal > 0) (total.toFloat() / goal).coerceIn(0f, 1f) else 0f
    val animated by animateFloatAsState(progress, label = "progress")
    val track = MaterialTheme.colorScheme.primaryContainer
    val bar = MaterialTheme.colorScheme.primary
    Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 22.dp.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, topLeft = topLeft, size = arcSize, style = Stroke(stroke))
            drawArc(bar, -90f, 360f * animated, false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$total ml", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("/ $goal ml", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("%${(progress * 100).toInt()}", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun WeekChart(week: List<Pair<LocalDate, Int>>, goal: Int) {
    val max = maxOf(goal, week.maxOf { it.second }).coerceAtLeast(1)
    val primary = MaterialTheme.colorScheme.primary
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Son 7 gün", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom,
            ) {
                week.forEach { (date, ml) ->
                    Column(
                        Modifier.fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(if (ml > 0) "%.1f".format(ml / 1000f) else "", style = MaterialTheme.typography.labelSmall)
                        Box(
                            Modifier
                                .width(24.dp)
                                .fillMaxHeight((ml.toFloat() / max).coerceIn(0.03f, 1f) * 0.72f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (ml >= goal) primary else primary.copy(alpha = 0.4f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            date.dayOfWeek.getDisplayName(TextStyle.SHORT, TR),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (date == LocalDate.now()) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
            Text(
                "Litre cinsinden · koyu çubuk = hedefe ulaşılan gün",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CustomAmountDialog(onDismiss: () -> Unit, onAdd: (Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    val ml = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Miktar ekle") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(4) },
                label = { Text("Miktar (ml)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = { onAdd(ml!!) }, enabled = ml != null && ml in 1..3000) { Text("Ekle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
