package com.sutakip.app.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sutakip.app.MainActivity
import com.sutakip.app.MedAlarmActivity
import com.sutakip.app.R
import com.sutakip.app.data.Medicine
import com.sutakip.app.data.Repo
import com.sutakip.app.data.formatMinute

object Notifications {
    // Kanal sesi oluşturulduktan sonra değiştirilemediği için sesli kanallar yeni kimliklerle açıldı.
    const val CHANNEL_WATER = "water_drop"
    private const val MED_CHANNEL_PREFIX = "medicine_alarm_v"
    private val OLD_CHANNELS = listOf("water", "medicine", "medicine_alarm")

    /** İlaç kanalının güncel kimliği (ses değiştikçe sürüm numarası artar). */
    fun medChannelId() = MED_CHANNEL_PREFIX + Repo.medChannelVersion

    data class AlarmSound(val key: String, val label: String, val raw: Int?)

    val alarmSounds = listOf(
        AlarmSound("marimba", "🎵 Marimba", R.raw.alarm_marimba),
        AlarmSound("crystal", "🔔 Kristal çan", R.raw.alarm_crystal),
        AlarmSound("bubbles", "🫧 Su kabarcıkları", R.raw.alarm_bubbles),
        AlarmSound("chime", "🌅 Sabah zili", R.raw.alarm_chime),
        AlarmSound("water", "💧 Su damlası", R.raw.water_drop),
        AlarmSound("system", "📱 Telefonun alarm sesi", null),
        AlarmSound("custom", "🎶 Telefondan seç…", null),
    )

    private fun rawUri(context: Context, res: Int): Uri =
        Uri.parse("android.resource://${context.packageName}/$res")

    private fun systemAlarmUri(): Uri =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    /** Verilen ses seçeneğinin çalınabilir adresi. */
    fun alarmSoundUri(context: Context, key: String = Repo.medSound, custom: String? = Repo.medSoundCustom): Uri {
        alarmSounds.firstOrNull { it.key == key }?.raw?.let { return rawUri(context, it) }
        if (key == "custom" && custom != null) return Uri.parse(custom)
        return systemAlarmUri()
    }

    val alarmAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** İlaç alarm sesini değiştirir: eski kanalı silip yeni sesle yenisini açar. */
    fun setMedSound(context: Context, key: String, custom: String? = null) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(medChannelId())
        Repo.medSound = key
        if (custom != null) Repo.medSoundCustom = custom
        Repo.medChannelVersion = Repo.medChannelVersion + 1
        createMedChannel(context)
    }

    private fun createMedChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(medChannelId(), "İlaç alarmları", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "İlaç saatinde, sen kapatana kadar alarm gibi çalar"
                setSound(alarmSoundUri(context), alarmAudioAttributes)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 500, 800, 500, 800)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true) // yalnızca kullanıcı izin verirse etkili olur
            }
        )
    }
    const val WATER_ID = 1

    /** Uygulama içinden "alarmı dene" bildiriminin kimliği. */
    const val TEST_ALARM_ID = 9_999

    /** Her ilaç saati için tek bildirim. */
    fun slotNotificationId(minute: Int) = 10_000 + minute

    private val waterMessages = listOf(
        "Bir bardak su içme zamanı! 💧",
        "Vücudun suya ihtiyaç duyuyor, bir yudum al 💦",
        "Su molası! Hedefine bir adım daha yaklaş 🚰",
        "Kendini yorgun mu hissediyorsun? Belki sadece susamışsındır 💧",
        "Hatırlatma: Bir bardak su iç, kendine iyi bak 🌊",
    )

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        OLD_CHANNELS.forEach { nm.deleteNotificationChannel(it) }

        val waterSound = Uri.parse("android.resource://${context.packageName}/${R.raw.water_drop}")
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WATER, "Su hatırlatmaları", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Gün içinde su içmeni su damlası sesiyle hatırlatır"
                setSound(
                    waterSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 120, 120, 120)
            }
        )

        // Eski sürümlerden kalan ilaç kanallarını temizle
        nm.notificationChannels
            .filter { it.id.startsWith(MED_CHANNEL_PREFIX) && it.id != medChannelId() }
            .forEach { nm.deleteNotificationChannel(it.id) }
        createMedChannel(context)
    }

    fun enabled(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Android 14+ tam ekran alarm izni. */
    fun canFullScreen(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    private fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun showWater(context: Context) {
        if (!hasPermission(context)) return
        val cup = Repo.cupMl
        val total = Repo.total()
        val goal = Repo.goalMl
        val drinkIntent = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_DRINK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (Repo.name.isNotBlank()) "${Repo.name}, ${waterMessages.random().replaceFirstChar { it.lowercase() }}"
        else waterMessages.random()
        val n = NotificationCompat.Builder(context, CHANNEL_WATER)
            .setSmallIcon(R.drawable.ic_stat_drop)
            .setContentTitle(title)
            .setContentText("Bugün: $total / $goal ml · Kalan: ${(goal - total).coerceAtLeast(0)} ml")
            .setProgress(goal, total.coerceAtMost(goal), false)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, "+$cup ml içtim", drinkIntent)
            .build()
        NotificationManagerCompat.from(context).notify(WATER_ID, n)
    }

    /** Deneme alarmında gösterilen örnek ilaçlar. */
    val testMedicines = listOf(
        Medicine(-1, "Deneme ilacı 1", "1 tablet", emptyList()),
        Medicine(-2, "Deneme ilacı 2", "Tok karnına", emptyList()),
    )

    /**
     * O saatte alınmamış tüm ilaçları tek alarmda gösterir.
     * Ses, kullanıcı bir butona basana kadar tekrar tekrar çalar.
     */
    fun showMedicineAlarm(context: Context, minute: Int, test: Boolean = false) {
        if (!hasPermission(context)) return
        val meds = if (test) testMedicines else Repo.medsPendingAt(minute)
        if (meds.isEmpty()) return
        val nid = if (test) TEST_ALARM_ID else slotNotificationId(minute)
        fun action(action: String, req: Int) = PendingIntent.getBroadcast(
            context, req,
            Intent(context, ActionReceiver::class.java)
                .setAction(action)
                .putExtra(ActionReceiver.EXTRA_MINUTE, minute)
                .putExtra(ActionReceiver.EXTRA_TEST, test),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmScreen = PendingIntent.getActivity(
            context, nid,
            MedAlarmActivity.intent(context, minute, test),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun line(m: Medicine) = if (m.dose.isBlank()) m.name else "${m.name} — ${m.dose}"
        val title = if (meds.size == 1) "💊 İlaç zamanı: ${meds[0].name}"
        else "💊 İlaç zamanı: ${meds.size} ilaç (${formatMinute(minute)})"
        val text = if (meds.size == 1) line(meds[0]) + " · Saat " + formatMinute(minute)
        else meds.joinToString(", ") { it.name }
        val style = NotificationCompat.InboxStyle().setBigContentTitle(title)
        meds.forEach { style.addLine("• " + line(it)) }
        val n = NotificationCompat.Builder(context, medChannelId())
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(style)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(alarmScreen)
            .setFullScreenIntent(alarmScreen, true) // kilit ekranında alarm sayfasını açar
            .setOngoing(true) // yanlışlıkla kaydırıp kapatılmasın
            .setAutoCancel(false)
            .addAction(0, if (meds.size == 1) "Aldım ✓" else "Hepsini aldım ✓", action(ActionReceiver.ACTION_MED_TAKEN, nid))
            .addAction(0, "10 dk ertele", action(ActionReceiver.ACTION_MED_SNOOZE, nid + 500_000))
            .build()
        n.flags = n.flags or Notification.FLAG_INSISTENT
        NotificationManagerCompat.from(context).notify(nid, n)
    }

    fun isActive(context: Context, id: Int): Boolean =
        context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == id }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)
}
