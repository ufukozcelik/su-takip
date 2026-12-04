package com.sutakip.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sutakip.app.data.Repo

/** Zamanı gelen alarmları karşılar ve bildirimi gösterir. */
class AlarmReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_WATER = "com.sutakip.app.WATER"
        const val ACTION_MED_SLOT = "com.sutakip.app.MED_SLOT"
        const val ACTION_MED_SNOOZE = "com.sutakip.app.MED_SLOT_SNOOZE"

        // İlk sürümden kalan alarmlar (güncellemeden sonra bir kez çalabilir)
        const val ACTION_LEGACY_MED = "com.sutakip.app.MED"
        const val ACTION_LEGACY_MED_SNOOZE = "com.sutakip.app.MED_SNOOZE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        when (intent.action) {
            ACTION_WATER -> {
                val recentlyDrank = System.currentTimeMillis() - Repo.lastIntakeTime() < 20 * 60_000L
                val goalReached = Repo.total() >= Repo.goalMl
                if (Repo.remindersOn && Scheduler.isAwake(Scheduler.nowMinute()) && !goalReached && !recentlyDrank) {
                    Notifications.showWater(context)
                }
                Scheduler.scheduleWater(context)
            }
            ACTION_MED_SLOT, ACTION_MED_SNOOZE, ACTION_LEGACY_MED, ACTION_LEGACY_MED_SNOOZE -> {
                val minute = intent.getIntExtra(ActionReceiver.EXTRA_MINUTE, -1)
                if (minute < 0) return
                if (Repo.medsPendingAt(minute).isNotEmpty()) Notifications.showMedicineAlarm(context, minute)
                when (intent.action) {
                    ACTION_MED_SLOT -> if (Repo.medicines().any { minute in it.times }) Scheduler.scheduleSlot(context, minute)
                    ACTION_LEGACY_MED -> Scheduler.syncMedicines(context)
                }
            }
        }
    }
}

/** Bildirim üzerindeki butonları ("içtim", "aldım", "ertele") karşılar. */
class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_DRINK = "com.sutakip.app.DRINK"
        const val ACTION_MED_TAKEN = "com.sutakip.app.MED_TAKEN"
        const val ACTION_MED_SNOOZE = "com.sutakip.app.MED_SNOOZE_BTN"
        const val EXTRA_MINUTE = "minute"
        const val EXTRA_TEST = "test"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        val minute = intent.getIntExtra(EXTRA_MINUTE, -1)
        val test = intent.getBooleanExtra(EXTRA_TEST, false)
        when (intent.action) {
            ACTION_DRINK -> {
                Repo.addIntake(Repo.cupMl)
                Notifications.cancel(context, Notifications.WATER_ID)
                Scheduler.scheduleWater(context)
            }
            ACTION_MED_TAKEN -> MedActions.takeAll(context, minute, test)
            ACTION_MED_SNOOZE -> MedActions.snooze(context, minute, test)
        }
    }
}

/** "Aldım" / "Ertele" işlemleri: bildirim butonları, alarm ekranı ve uygulama ortak kullanır. */
object MedActions {
    private fun notificationId(minute: Int, test: Boolean) =
        if (test) Notifications.TEST_ALARM_ID else Notifications.slotNotificationId(minute)

    /** O saatteki bugünkü tüm ilaçları alındı olarak işaretler ve alarmı susturur. */
    fun takeAll(context: Context, minute: Int, test: Boolean = false) {
        Notifications.cancel(context, notificationId(minute, test))
        if (!test) Repo.medsDueAt(minute).forEach { Repo.setTaken(it.id, minute, true) }
    }

    fun snooze(context: Context, minute: Int, test: Boolean = false) {
        Notifications.cancel(context, notificationId(minute, test))
        if (!test) Scheduler.scheduleSlotSnooze(context, minute)
    }

    /** Uygulamadan tek bir ilaç işaretlendiğinde; o saatte alınmamış ilaç kalmadıysa alarmı kapatır. */
    fun setOne(context: Context, medId: Int, minute: Int, taken: Boolean) {
        Repo.setTaken(medId, minute, taken)
        if (Repo.medsPendingAt(minute).isEmpty()) Notifications.cancel(context, Notifications.slotNotificationId(minute))
    }
}

/** Telefon açıldığında, uygulama güncellendiğinde veya saat değiştiğinde alarmları yeniden kurar. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        Scheduler.rescheduleAll(context)
    }
}
