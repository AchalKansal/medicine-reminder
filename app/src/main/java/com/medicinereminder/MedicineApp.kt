package com.medicinereminder

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import com.medicinereminder.notification.NotificationHelper
import java.util.Locale

class MedicineApp : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
    }

    override fun attachBaseContext(base: Context) {
        val prefs = base.getSharedPreferences("app_prefs", MODE_PRIVATE)
        val langCode = prefs.getString("language", "en") ?: "en"
        val locale = Locale(langCode)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        val context = base.createConfigurationContext(config)
        super.attachBaseContext(context)
    }
}
