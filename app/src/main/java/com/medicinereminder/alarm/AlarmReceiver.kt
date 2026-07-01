package com.medicinereminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.medicinereminder.data.ReminderDatabase
import com.medicinereminder.data.ReminderRepository
import com.medicinereminder.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> rescheduleAllAlarms(context)
            "com.medicinereminder.ALARM_TRIGGER" -> handleAlarm(context, intent)
        }
    }

    private fun handleAlarm(context: Context, intent: Intent) {
        val reminderId = intent.getIntExtra("reminder_id", -1)
        // Bug fix: guard against malformed/spoofed broadcasts
        if (reminderId == -1) return

        val reminderName = intent.getStringExtra("reminder_name") ?: return
        val reminderPlace = intent.getStringExtra("reminder_place")
        val reminderImageUri = intent.getStringExtra("reminder_image_uri")
        val isRegular = intent.getBooleanExtra("reminder_is_regular", false)
        val hour = intent.getIntExtra("reminder_hour", 0)
        val minute = intent.getIntExtra("reminder_minute", 0)

        // Bug fix: bitmap loading is I/O — do it off the main thread.
        // goAsync() keeps the receiver alive until pendingResult.finish() is called.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationHelper.showAlarmNotification(
                    context = context,
                    reminderId = reminderId,
                    medicineName = reminderName,
                    place = reminderPlace,
                    imageUri = reminderImageUri,
                    isRegular = isRegular,
                    hour = hour,
                    minute = minute
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun rescheduleAllAlarms(context: Context) {
        // Bug fix: goAsync() so the process isn't killed before the coroutine completes
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = ReminderDatabase.getDatabase(context)
                val repo = ReminderRepository(db.reminderDao())
                repo.getActiveRemindersSync().forEach { reminder ->
                    AlarmScheduler.scheduleAlarm(context, reminder)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
