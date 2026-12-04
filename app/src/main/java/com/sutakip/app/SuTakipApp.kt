package com.sutakip.app

import android.app.Application
import com.sutakip.app.data.Repo
import com.sutakip.app.notify.Notifications

class SuTakipApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Notifications.createChannels(this)
    }
}
