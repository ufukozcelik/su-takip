package com.sutakip.app

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sutakip.app.data.Medicine
import com.sutakip.app.data.Repo
import com.sutakip.app.data.formatMinute
import com.sutakip.app.notify.MedActions
import com.sutakip.app.notify.Notifications
import com.sutakip.app.ui.SuTakipTheme

/**
 * İlaç saatinde (kilit ekranı üzerinde de) açılan alarm sayfası.
 * Ses ve titreşimi bildirim kendisi tekrar tekrar çalar; buradaki butonlar bildirimi kapatıp sesi susturur.
 */
class MedAlarmActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_MINUTE = "minute"
        private const val EXTRA_TEST = "test"

        fun intent(context: Context, minute: Int, test: Boolean): Intent =
            Intent(context, MedAlarmActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .putExtra(EXTRA_MINUTE, minute)
                .putExtra(EXTRA_TEST, test)
    }

    private var minute = -1
    private var test = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        enableEdgeToEdge()
        Repo.init(this)
        minute = intent.getIntExtra(EXTRA_MINUTE, -1)
        test = intent.getBooleanExtra(EXTRA_TEST, false)
        val meds: List<Medicine> = if (test) Notifications.testMedicines else Repo.medsPendingAt(minute)
        if (meds.isEmpty()) {
            finish()
            return
        }

        setContent {
            SuTakipTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("💊", fontSize = 96.sp)
                        Spacer(Modifier.height(16.dp))
                        Text("İlaç zamanı", style = MaterialTheme.typography.titleLarge)
                        Text(formatMinute(minute), fontSize = 48.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(16.dp))
                        Column(
                            Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            meds.forEach { med ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        med.name,
                                        fontSize = if (meds.size == 1) 36.sp else 26.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (med.dose.isNotBlank()) {
                                        Text(med.dose, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(40.dp))
                        Button(
                            onClick = { MedActions.takeAll(this@MedAlarmActivity, minute, test); finish() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp),
                        ) { Text(if (meds.size == 1) "Aldım ✓" else "Hepsini aldım ✓", fontSize = 20.sp) }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { MedActions.snooze(this@MedAlarmActivity, minute, test); finish() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        ) { Text("10 dakika ertele", fontSize = 18.sp) }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Bildirimdeki butonla zaten kapatıldıysa bu sayfayı da kapat.
        val id = if (test) Notifications.TEST_ALARM_ID else Notifications.slotNotificationId(minute)
        if (!Notifications.isActive(this, id)) finish()
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
