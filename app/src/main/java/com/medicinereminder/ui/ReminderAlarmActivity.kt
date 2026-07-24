package com.medicinereminder.ui

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.WindowManager
import androidx.lifecycle.ViewModelProvider
import com.medicinereminder.R
import com.medicinereminder.alarm.AlarmScheduler
import com.medicinereminder.databinding.ActivityReminderAlarmBinding
import com.medicinereminder.notification.NotificationHelper

class ReminderAlarmActivity : BaseActivity() {

    private lateinit var binding: ActivityReminderAlarmBinding
    private lateinit var viewModel: ReminderViewModel
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    private var reminderId: Int = -1
    private var reminderName: String = ""
    private var reminderPlace: String? = null
    private var reminderImageUri: String? = null
    private var isRegular: Boolean = false
    private var hour: Int = 0
    private var minute: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen on and show over lock screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }

        binding = ActivityReminderAlarmBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyTopInsetPadding(binding.root)
        applyBottomInsetPadding(binding.root)

        viewModel = ViewModelProvider(this)[ReminderViewModel::class.java]

        readIntent()
        displayReminderInfo()
        startAlarmSound()
        startVibration()
        setupButtons()
    }

    private fun readIntent() {
        reminderId = intent.getIntExtra("reminder_id", -1)
        reminderName = intent.getStringExtra("reminder_name") ?: getString(R.string.app_name)
        reminderPlace = intent.getStringExtra("reminder_place")
        reminderImageUri = intent.getStringExtra("reminder_image_uri")
        isRegular = intent.getBooleanExtra("reminder_is_regular", false)
        hour = intent.getIntExtra("reminder_hour", 0)
        minute = intent.getIntExtra("reminder_minute", 0)
    }

    private fun displayReminderInfo() {
        binding.tvAlarmMedicineName.text = reminderName

        if (!reminderPlace.isNullOrEmpty()) {
            binding.tvAlarmPlace.visibility = View.VISIBLE
            binding.tvAlarmPlace.text = getString(R.string.label_place_value, reminderPlace)
        } else {
            binding.tvAlarmPlace.visibility = View.GONE
        }

        if (!reminderImageUri.isNullOrEmpty()) {
            binding.ivAlarmMedicine.visibility = View.VISIBLE
            try {
                binding.ivAlarmMedicine.setImageURI(Uri.parse(reminderImageUri))
            } catch (e: Exception) {
                binding.ivAlarmMedicine.visibility = View.GONE
            }
        } else {
            binding.ivAlarmMedicine.visibility = View.GONE
        }
    }

    private fun startAlarmSound() {
        try {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: return
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@ReminderAlarmActivity, alarmUri)
                isLooping = true
                // prepareAsync() returns immediately; start() is called in the callback
                // so onCreate() is never blocked waiting for the audio service.
                setOnPreparedListener { it.start() }
                setOnErrorListener { _, _, _ -> true /* handle silently */ }
                prepareAsync()
            }
        } catch (e: Exception) {
            // Fallback silently if audio setup fails
        }
    }

    private fun startVibration() {
        try {
            val pattern = longArrayOf(0, 1000, 500, 1000, 500)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibrator = manager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        } catch (e: Exception) {
            // Fallback silently
        }
    }

    private fun setupButtons() {
        binding.btnSnooze.setOnClickListener {
            snooze()
        }
        binding.btnClose.setOnClickListener {
            closeReminder()
        }
    }

    private fun snooze() {
        stopAlarm()
        NotificationHelper.cancelAlarmNotification(this, reminderId)
        if (reminderId != -1) {
            val tempReminder = com.medicinereminder.data.Reminder(
                id = reminderId, name = reminderName, timeHour = hour, timeMinute = minute,
                imageUri = reminderImageUri, place = reminderPlace, isRegular = isRegular
            )
            AlarmScheduler.scheduleSnooze(this, tempReminder, 5)
        }
        finish()
    }

    private fun closeReminder() {
        stopAlarm()
        NotificationHelper.cancelAlarmNotification(this, reminderId)
        if (reminderId == -1) {
            finish()
            return
        }
        if (isRegular) {
            val tempReminder = com.medicinereminder.data.Reminder(
                id = reminderId, name = reminderName, timeHour = hour, timeMinute = minute,
                imageUri = reminderImageUri, place = reminderPlace, isRegular = true
            )
            AlarmScheduler.scheduleAlarm(this, tempReminder)
            NotificationHelper.showCompletedNotification(this, reminderId, reminderName)
            finish()
        } else {
            // Wait for the DB write to complete before finishing — otherwise
            // viewModelScope is cancelled mid-coroutine and the row is never updated
            viewModel.markCompleted(reminderId) {
                NotificationHelper.showCompletedNotification(this, reminderId, reminderName)
                finish()
            }
        }
    }

    private fun stopAlarm() {
        mediaPlayer?.apply {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        vibrator?.cancel()
    }

    override fun onDestroy() {
        stopAlarm()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Intentionally block back navigation — user must tap Snooze or Done
    }
}
