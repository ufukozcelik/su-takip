package com.sutakip.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.sutakip.app.data.Repo
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Hatırlatmaları AlarmManager ile kurar. Her alarm çaldığında bir sonrakini kurar (zincir).
 * Telefon yeniden başlatılınca [BootReceiver] hepsini yeniden kurar.
 */
object Scheduler {
    private const val WATER_REQ = 1
    private const val MAX_TIMES = 1440

    fun rescheduleAll(context: Context) {
        scheduleWater(context)
        syncMedicines(context)
    }

    // ---------- Su ----------
    private fun waterIntent(context: Context, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
        PendingIntent.getBroadcast(
            context, WATER_REQ,
            Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_WATER),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    fun isAwake(minuteOfDay: Int): Boolean {
        val wake = Repo.wakeMin
        val sleep = Repo.sleepMin
        return if (wake < sleep) minuteOfDay in wake until sleep
        else minuteOfDay >= wake || minuteOfDay < sleep // gece yarısından sonra uyuyanlar için
    }

    fun nowMinute(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

    /** Şu andan itibaren bir sonraki su hatırlatma zamanı. */
    private fun nextWaterTime(): LocalDateTime {
        val now = LocalDateTime.now()
        val candidate = now.plusMinutes(Repo.intervalMin.toLong())
        if (isAwake(candidate.hour * 60 + candidate.minute)) return candidate
        // Uyku saatine denk geldi: bir sonraki uyanıştan 30 dk sonra hatırlat
        val wakePlus = Repo.wakeMin + 30
        var next = LocalDate.now().atTime((wakePlus / 60) % 24, wakePlus % 60)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return next
    }

    fun scheduleWater(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        waterIntent(context)?.let { am.cancel(it) }
        if (!Repo.onboarded || !Repo.remindersOn) {
            Repo.nextWaterAt = 0L
            return
        }
        val at = nextWaterTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        Repo.nextWaterAt = at
        setAlarm(context, at, waterIntent(context)!!)
    }

    // ---------- İlaç ----------
    // Alarmlar ilaç başına değil saat başına kurulur: aynı saatteki tüm ilaçlar tek alarmda toplanır.
    private const val SLOT_REQ_BASE = 100_000

    private fun slotIntent(context: Context, minute: Int, snooze: Boolean, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            SLOT_REQ_BASE + minute + if (snooze) MAX_TIMES else 0,
            Intent(context, AlarmReceiver::class.java)
                .setAction(if (snooze) AlarmReceiver.ACTION_MED_SNOOZE else AlarmReceiver.ACTION_MED_SLOT)
                .putExtra(ActionReceiver.EXTRA_MINUTE, minute),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    /** İlaç saatlerinin tümü (her gün çalışır; o gün içilecek ilaç yoksa alarm sessizce geçer). */
    private fun activeMinutes(): Set<Int> = Repo.medicines().flatMap { it.times }.toSet()

    /**
     * Tüm ilaç alarmlarını güncel listeye göre kurar.
     * removedMinutes: silinen ilaçların saatleri; artık kimse kullanmıyorsa alarmları iptal edilir.
     */
    fun syncMedicines(context: Context, removedMinutes: Collection<Int> = emptyList()) {
        cancelLegacyMedicineAlarms(context)
        val active = activeMinutes()
        active.forEach { scheduleSlot(context, it) }
        val am = context.getSystemService(AlarmManager::class.java)
        (removedMinutes.toSet() - active).forEach { minute ->
            listOf(false, true).forEach { snooze ->
                slotIntent(context, minute, snooze, PendingIntent.FLAG_NO_CREATE)?.let {
                    am.cancel(it)
                    it.cancel()
                }
            }
            Notifications.cancel(context, Notifications.slotNotificationId(minute))
        }
    }

    fun scheduleSlot(context: Context, minute: Int) {
        var at = LocalDate.now().atTime(minute / 60, minute % 60)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setAlarm(context, ms, slotIntent(context, minute, false, PendingIntent.FLAG_UPDATE_CURRENT)!!)
    }

    fun scheduleSlotSnooze(context: Context, minute: Int, delayMin: Int = 10) {
        val at = System.currentTimeMillis() + delayMin * 60_000L
        setAlarm(context, at, slotIntent(context, minute, true, PendingIntent.FLAG_UPDATE_CURRENT)!!)
    }

    /** İlk sürümdeki ilaç başına kurulan alarmları temizler. */
    private fun cancelLegacyMedicineAlarms(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        Repo.medicines().forEach { med ->
            med.times.forEach { minute ->
                listOf(false, true).forEach { snooze ->
                    PendingIntent.getBroadcast(
                        context,
                        med.id * MAX_TIMES * 2 + minute + if (snooze) MAX_TIMES else 0,
                        Intent(context, AlarmReceiver::class.java)
                            .setAction(if (snooze) AlarmReceiver.ACTION_LEGACY_MED_SNOOZE else AlarmReceiver.ACTION_LEGACY_MED),
                        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                    )?.let {
                        am.cancel(it)
                        it.cancel()
                    }
                }
            }
        }
    }

    // ---------- Ortak ----------
    fun canExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun setAlarm(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            if (canExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}
