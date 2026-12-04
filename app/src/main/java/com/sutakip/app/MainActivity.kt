package com.sutakip.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sutakip.app.data.Repo
import com.sutakip.app.notify.Scheduler
import com.sutakip.app.ui.MainScreen
import com.sutakip.app.ui.OnboardingScreen
import com.sutakip.app.ui.SuTakipTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Alarmlar herhangi bir sebeple silindiyse (ör. uygulama zorla durdurulduysa) yeniden kur.
        if (Repo.onboarded) Scheduler.rescheduleAll(this)
        setContent {
            SuTakipTheme {
                val tick by Repo.changes.collectAsState()
                if (tick >= 0 && Repo.onboarded) MainScreen() else OnboardingScreen()
            }
        }
    }
}
