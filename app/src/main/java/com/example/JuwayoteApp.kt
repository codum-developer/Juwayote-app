package com.example

import android.app.Application
import com.example.workers.JuwayoteNotificationChannels

class JuwayoteApp : Application() {
    override fun onCreate() {
        super.onCreate()
        JuwayoteNotificationChannels.createChannels(this)
    }
}
