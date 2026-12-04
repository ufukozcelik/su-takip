package com.sutakip.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sutakip.app.data.Medicine
import com.sutakip.app.data.Repo
import com.sutakip.app.data.formatMinute
import com.sutakip.app.notify.MedActions
import com.sutakip.app.notify.Notifications
import com.sutakip.app.notify.Scheduler
import java.time.LocalDate

/** 1 = Pazartesi … 7 = Pazar */
private val dayNames = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
private fun dayName(d: Int) = dayNames[d - 1]
private fun daysText(days: Set<Int>) =
    if (days.isEmpty()) "Her gün" else days.sorted().joinToString(", ") { dayName(it) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicinesScreen(padding: PaddingValues) {
    val context = LocalContext.current
    val tick by Repo.changes.collectAsState()
    val meds = remember(tick) { Repo.medicines() }
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = her gün, 1 = belirli günler
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Medicine?>(null) }
    var toDelete by remember { mutableStateOf<Medicine?>(null) }
    var exactOk by remember { mutableStateOf(Scheduler.canExact(context)) }
    var fullScreenOk by remember { mutableStateOf(Notifications.canFullScreen(context)) }
    LifecycleResumeEffect(Unit) {
        exactOk = Scheduler.canExact(context)
        fullScreenOk = Notifications.canFullScreen(context)
        onPauseOrDispose { }
    }
    val daily = meds.filter { it.daily }
    val weekly = meds.filterNot { it.daily }
    val shown = if (tab == 0) daily else weekly
    val today = LocalDate.now()

    Box(
        Modifier
            .fillMaxSize()
            .padding(padding)
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    Text("İlaçlarım", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Aynı saatteki ilaçların tek alarmda birlikte çalar. Alarm \"Aldım\" diyene kadar susmaz.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { NotificationBanner() }
            if (!exactOk) {
                item {
                    InfoCard(
                        "⏰ Tam zamanında alarm",
                        "Alarmın dakikası dakikasına çalması için \"Alarm ve hatırlatıcılar\" iznini aç. Kapalıyken birkaç dakika gecikebilir.",
                    ) { openExactAlarmSettings(context) }
                }
            }
            if (!fullScreenOk) {
                item {
                    InfoCard(
                        "📱 Kilit ekranında alarm",
                        "Telefon kilitliyken alarmın tam ekran açılması için \"Tam ekran bildirimler\" iznini aç.",
                    ) { openFullScreenSettings(context) }
                }
            }
            item {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Her gün (${daily.size})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Belirli günler (${weekly.size})") })
                }
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        if (tab == 0) "Her gün içtiğin ilaç yok. Aşağıdaki \"İlaç ekle\" ile ekleyebilirsin; alarmları her gün aynı saatte çalar."
                        else "Haftanın belirli günlerinde içtiğin ilaç yok (ör. sadece Pazartesi ve Perşembe). Aşağıdan ekleyebilirsin.",
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(shown, key = { it.id }) { med ->
                Card(onClick = { editing = med }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("💊 ${med.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (med.dose.isNotBlank()) Text(med.dose, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "🔁 ${daysText(med.days)} · ${med.times.joinToString(", ") { formatMinute(it) }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { editing = med }) { Icon(Icons.Filled.Edit, contentDescription = "Düzenle") }
                            IconButton(onClick = { toDelete = med }) { Icon(Icons.Filled.Delete, contentDescription = "Sil") }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (med.dueOn(today)) {
                            Text("Bugün:", style = MaterialTheme.typography.labelLarge)
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                med.times.forEach { minute ->
                                    val taken = Repo.isTaken(med.id, minute)
                                    FilterChip(
                                        selected = taken,
                                        onClick = { MedActions.setOne(context, med.id, minute, !taken) },
                                        label = { Text(formatMinute(minute) + if (taken) " ✓" else "") },
                                    )
                                }
                            }
                        } else {
                            Text(
                                "Bugün içilmeyecek",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { Notifications.showMedicineAlarm(context, Scheduler.nowMinute(), test = true) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("🔔 İlaç alarmını dene") }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("İlaç ekle") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    if (showAdd) {
        MedicineDialog(
            editing = null,
            initialDaily = tab == 0,
            onDismiss = { showAdd = false },
            onSave = { items, times, days ->
                Repo.addMedicines(items, times, days)
                Scheduler.syncMedicines(context)
                tab = if (days.isEmpty()) 0 else 1
                showAdd = false
            },
        )
    }
    editing?.let { med ->
        MedicineDialog(
            editing = med,
            initialDaily = med.daily,
            onDismiss = { editing = null },
            onDelete = { editing = null; toDelete = med },
            onSave = { items, times, days ->
                // İlk satır düzenlenen ilaçtır; eklenen yeni satırlar aynı saatlerle yeni ilaç olarak kaydedilir.
                val (name, dose) = items.first()
                Repo.updateMedicine(med.copy(name = name, dose = dose, times = times, days = days))
                if (items.size > 1) Repo.addMedicines(items.drop(1), times, days)
                Scheduler.syncMedicines(context, removedMinutes = med.times)
                tab = if (days.isEmpty()) 0 else 1
                editing = null
            },
        )
    }
    toDelete?.let { med ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("İlacı sil") },
            text = { Text("\"${med.name}\" ve alarmları silinsin mi?") },
            confirmButton = {
                TextButton(onClick = {
                    Repo.deleteMedicine(med.id)
                    Scheduler.syncMedicines(context, removedMinutes = med.times)
                    toDelete = null
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun InfoCard(title: String, text: String, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(text)
            TextButton(onClick = onClick) { Text("İzni aç") }
        }
    }
}

private data class MedRow(val name: String = "", val dose: String = "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicineDialog(
    editing: Medicine?,
    initialDaily: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit = {},
    onSave: (items: List<Pair<String, String>>, times: List<Int>, days: Set<Int>) -> Unit,
) {
    val context = LocalContext.current
    val rows = remember {
        mutableStateListOf(if (editing != null) MedRow(editing.name, editing.dose) else MedRow())
    }
    val times = remember { mutableStateListOf(*(editing?.times ?: listOf(9 * 60)).toTypedArray()) }
    var daily by remember { mutableStateOf(initialDaily) }
    val days = remember { mutableStateListOf(*(editing?.days?.sorted() ?: emptyList()).toTypedArray()) }

    // Düzenlemede ilk satır (mevcut ilaç) boş bırakılamaz; diğer boş satırlar yok sayılır.
    val filled = if (editing != null) listOf(rows[0]) + rows.drop(1).filter { it.name.isNotBlank() }
    else rows.filter { it.name.isNotBlank() }
    val valid = filled.isNotEmpty() && filled[0].name.isNotBlank() && times.isNotEmpty() && (daily || days.isNotEmpty())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (editing != null) "İlacı düzenle" else "İlaç ekle", modifier = Modifier.weight(1f))
                if (editing != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Sil") }
                }
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEachIndexed { i, row ->
                    if (i > 0) HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (editing != null && i > 0) "Yeni ilaç" else "${i + 1}. ilaç",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (rows.size > 1 && !(editing != null && i == 0)) {
                            IconButton(onClick = { rows.removeAt(i) }) { Icon(Icons.Filled.Close, contentDescription = "Kaldır") }
                        }
                    }
                    OutlinedTextField(
                        value = row.name, onValueChange = { rows[i] = row.copy(name = it.take(40)) },
                        label = { Text("İlaç adı") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = row.dose, onValueChange = { rows[i] = row.copy(dose = it.take(40)) },
                        label = { Text("Doz (isteğe bağlı)") }, placeholder = { Text("ör. 1 tablet, tok karnına") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
                TextButton(onClick = { rows.add(MedRow()) }) { Text("+ Aynı saate başka ilaç ekle") }

                HorizontalDivider()
                Text("Saatler", style = MaterialTheme.typography.titleSmall)
                times.sorted().forEach { minute ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            showTimePicker(context, minute) { new ->
                                val i = times.indexOf(minute)
                                if (i >= 0 && new !in times) times[i] = new
                            }
                        }) { Text("⏰ " + formatMinute(minute)) }
                        if (times.size > 1) {
                            IconButton(onClick = { times.remove(minute) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Kaldır")
                            }
                        }
                    }
                }
                TextButton(onClick = {
                    showTimePicker(context, 20 * 60) { if (it !in times) times.add(it) }
                }) { Text("+ Saat ekle") }

                HorizontalDivider()
                Text("Hangi günler?", style = MaterialTheme.typography.titleSmall)
                ChipChoice(listOf(true to "Her gün", false to "Belirli günler"), daily) { daily = it }
                if (!daily) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (1..7).forEach { d ->
                            FilterChip(
                                selected = d in days,
                                onClick = { if (d in days) days.remove(d) else days.add(d) },
                                label = { Text(dayName(d)) },
                            )
                        }
                    }
                }
                Text(
                    "Saate dokunarak değiştirebilirsin. Buradaki tüm ilaçlar aynı saat ve günlerde, tek alarmda çalar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        filled.map { it.name.trim() to it.dose.trim() },
                        times.toList(),
                        if (daily) emptySet() else days.toSet(),
                    )
                },
                enabled = valid,
            ) {
                Text(
                    when {
                        editing != null -> "Kaydet"
                        filled.size > 1 -> "${filled.size} ilacı kaydet"
                        else -> "Kaydet"
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
