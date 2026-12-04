package com.sutakip.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class IntakeEntry(val time: Long, val ml: Int)

/**
 * times: günün dakikası cinsinden (ör. 08:30 -> 510)
 * days: haftanın günleri (1 = Pazartesi … 7 = Pazar). Boşsa her gün.
 */
data class Medicine(
    val id: Int,
    val name: String,
    val dose: String,
    val times: List<Int>,
    val days: Set<Int> = emptySet(),
) {
    val daily: Boolean get() = days.isEmpty()
    fun dueOn(date: LocalDate): Boolean = days.isEmpty() || date.dayOfWeek.value in days
}

/**
 * Tüm uygulama verisi cihazda SharedPreferences içinde tutulur. Üyelik/sunucu yoktur.
 * Her değişiklikte [changes] artar; arayüz buna abone olarak kendini yeniler
 * (bildirimden "içtim" denildiğinde de ekran güncellenir).
 */
object Repo {
    private lateinit var prefs: SharedPreferences
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes

    private val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> _changes.update { it + 1 } }

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("sutakip", Context.MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(listener)
        cleanup()
    }

    // ---- Profil & ayarlar ----
    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(v) = prefs.edit { putBoolean("onboarded", v) }
    var name: String
        get() = prefs.getString("name", "") ?: ""
        set(v) = prefs.edit { putString("name", v) }
    var weightKg: Int
        get() = prefs.getInt("weight", 0)
        set(v) = prefs.edit { putInt("weight", v) }
    var age: Int
        get() = prefs.getInt("age", 0)
        set(v) = prefs.edit { putInt("age", v) }
    /** 0 = az hareketli, 1 = orta, 2 = çok aktif */
    var activity: Int
        get() = prefs.getInt("activity", 0)
        set(v) = prefs.edit { putInt("activity", v) }
    var hotClimate: Boolean
        get() = prefs.getBoolean("hot", false)
        set(v) = prefs.edit { putBoolean("hot", v) }
    var wakeMin: Int
        get() = prefs.getInt("wake", 8 * 60)
        set(v) = prefs.edit { putInt("wake", v) }
    var sleepMin: Int
        get() = prefs.getInt("sleep", 23 * 60)
        set(v) = prefs.edit { putInt("sleep", v) }
    var goalMl: Int
        get() = prefs.getInt("goal", 2000)
        set(v) = prefs.edit { putInt("goal", v) }
    var intervalMin: Int
        get() = prefs.getInt("interval", 60)
        set(v) = prefs.edit { putInt("interval", v) }
    var remindersOn: Boolean
        get() = prefs.getBoolean("reminders", true)
        set(v) = prefs.edit { putBoolean("reminders", v) }
    var cupMl: Int
        get() = prefs.getInt("cup", 250)
        set(v) = prefs.edit { putInt("cup", v) }
    /** İlaç alarm sesi: marimba, crystal, bubbles, chime, water, system, custom */
    var medSound: String
        get() = prefs.getString("medSound", "marimba") ?: "marimba"
        set(v) = prefs.edit { putString("medSound", v) }
    /** "custom" seçiliyken telefondan seçilen sesin adresi */
    var medSoundCustom: String?
        get() = prefs.getString("medSoundCustom", null)
        set(v) = prefs.edit { putString("medSoundCustom", v) }
    /** Ses her değiştiğinde artar; bildirim kanalı bu numarayla yeniden oluşturulur. */
    var medChannelVersion: Int
        get() = prefs.getInt("medChannelVer", 1)
        set(v) = prefs.edit { putInt("medChannelVer", v) }
    /** Bir sonraki su hatırlatmasının zamanı (epoch ms), yoksa 0 */
    var nextWaterAt: Long
        get() = prefs.getLong("nextWater", 0L)
        set(v) = prefs.edit { putLong("nextWater", v) }

    // ---- Su kayıtları ----
    private fun intakeKey(date: LocalDate) = "intake_$date"

    fun intake(date: LocalDate = LocalDate.now()): List<IntakeEntry> {
        val raw = prefs.getString(intakeKey(date), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val e = arr.getJSONArray(it)
                IntakeEntry(e.getLong(0), e.getInt(1))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveIntake(date: LocalDate, list: List<IntakeEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONArray().put(it.time).put(it.ml)) }
        prefs.edit { putString(intakeKey(date), arr.toString()) }
    }

    fun total(date: LocalDate = LocalDate.now()): Int = intake(date).sumOf { it.ml }

    fun addIntake(ml: Int) {
        val today = LocalDate.now()
        saveIntake(today, intake(today) + IntakeEntry(System.currentTimeMillis(), ml))
    }

    fun removeIntake(entry: IntakeEntry) {
        val date = Instant.ofEpochMilli(entry.time).atZone(ZoneId.systemDefault()).toLocalDate()
        saveIntake(date, intake(date).filterNot { it.time == entry.time })
    }

    fun lastIntakeTime(): Long = intake().maxOfOrNull { it.time } ?: 0L

    // ---- İlaçlar ----
    fun medicines(): List<Medicine> {
        val raw = prefs.getString("medicines", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                val t = o.getJSONArray("times")
                val d = o.optJSONArray("days")
                Medicine(
                    id = o.getInt("id"),
                    name = o.getString("name"),
                    dose = o.optString("dose", ""),
                    times = (0 until t.length()).map { i -> t.getInt(i) }.sorted(),
                    days = if (d == null) emptySet() else (0 until d.length()).map { i -> d.getInt(i) }.toSet(),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun medicine(id: Int): Medicine? = medicines().firstOrNull { it.id == id }

    private fun saveMedicines(list: List<Medicine>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("dose", m.dose)
                    .put("times", JSONArray(m.times))
                    .put("days", JSONArray(m.days.sorted()))
            )
        }
        prefs.edit { putString("medicines", arr.toString()) }
    }

    /** Aynı saat ve gün ayarıyla bir veya birden fazla ilaç ekler. items: (ad, doz) */
    fun addMedicines(items: List<Pair<String, String>>, times: List<Int>, days: Set<Int>): List<Medicine> {
        var id = prefs.getInt("nextMedId", 1)
        val added = items.map { (name, dose) -> Medicine(id++, name, dose, times.distinct().sorted(), days) }
        prefs.edit { putInt("nextMedId", id) }
        saveMedicines(medicines() + added)
        return added
    }

    /** Verilen saatte, verilen gün içilmesi gereken ilaçlar. */
    fun medsDueAt(minute: Int, date: LocalDate = LocalDate.now()): List<Medicine> =
        medicines().filter { minute in it.times && it.dueOn(date) }

    /** Verilen saatte henüz alınmamış ilaçlar. */
    fun medsPendingAt(minute: Int, date: LocalDate = LocalDate.now()): List<Medicine> =
        medsDueAt(minute, date).filterNot { isTaken(it.id, minute, date) }

    fun updateMedicine(med: Medicine) =
        saveMedicines(medicines().map { if (it.id == med.id) med.copy(times = med.times.distinct().sorted()) else it })

    fun deleteMedicine(id: Int) = saveMedicines(medicines().filterNot { it.id == id })

    private fun takenKey(date: LocalDate) = "medtaken_$date"

    fun isTaken(medId: Int, minute: Int, date: LocalDate = LocalDate.now()): Boolean =
        prefs.getStringSet(takenKey(date), emptySet())!!.contains("$medId@$minute")

    fun setTaken(medId: Int, minute: Int, taken: Boolean, date: LocalDate = LocalDate.now()) {
        val set = prefs.getStringSet(takenKey(date), emptySet())!!.toMutableSet()
        if (taken) set.add("$medId@$minute") else set.remove("$medId@$minute")
        prefs.edit { putStringSet(takenKey(date), set) }
    }

    /** Eski kayıtları temizler (su: 90 gün, ilaç işaretleri: 14 gün). */
    private fun cleanup() {
        val today = LocalDate.now()
        val old = prefs.all.keys.filter { key ->
            val (prefix, keep) = when {
                key.startsWith("intake_") -> "intake_" to 90L
                key.startsWith("medtaken_") -> "medtaken_" to 14L
                else -> return@filter false
            }
            val date = runCatching { LocalDate.parse(key.removePrefix(prefix)) }.getOrNull()
            date == null || date.isBefore(today.minusDays(keep))
        }
        if (old.isNotEmpty()) prefs.edit { old.forEach { remove(it) } }
    }
}

fun formatMinute(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)
