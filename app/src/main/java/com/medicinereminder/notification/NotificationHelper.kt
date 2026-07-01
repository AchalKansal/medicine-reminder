package com.medicinereminder.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.medicinereminder.R
import com.medicinereminder.ui.MainActivity
import com.medicinereminder.ui.ReminderAlarmActivity
import java.io.File

object NotificationHelper {

    private const val ALARM_CHANNEL_ID = "medicine_alarm_channel"
    private const val COMPLETED_CHANNEL_ID = "medicine_reminder_channel"
    const val COMPLETED_NOTIFICATION_ID_OFFSET = 10000

    fun createNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmChannel = NotificationChannel(
            ALARM_CHANNEL_ID,
            "Medicine Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen alarm when medicine is due"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
            enableVibration(true)
        }
        manager.createNotificationChannel(alarmChannel)

        val completedChannel = NotificationChannel(
            COMPLETED_CHANNEL_ID,
            "Medicine Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Confirmation after medicine is taken"
        }
        manager.createNotificationChannel(completedChannel)
    }

    fun showAlarmNotification(
        context: Context,
        reminderId: Int,
        medicineName: String,
        place: String?,
        imageUri: String?,
        isRegular: Boolean,
        hour: Int,
        minute: Int
    ) {
        val fullScreenIntent = Intent(context, ReminderAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("reminder_id", reminderId)
            putExtra("reminder_name", medicineName)
            putExtra("reminder_place", place)
            putExtra("reminder_image_uri", imageUri)
            putExtra("reminder_is_regular", isRegular)
            putExtra("reminder_hour", hour)
            putExtra("reminder_minute", minute)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context, reminderId, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (!place.isNullOrEmpty())
            "$medicineName  •  📍 $place"
        else
            medicineName

        val builder = NotificationCompat.Builder(context, ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_medicine)
            .setContentTitle(context.getString(R.string.alarm_title))
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .setOngoing(true)
            .setAutoCancel(false)

        // Load medicine image — shown as thumbnail when collapsed,
        // and as a large picture when the notification is expanded.
        val medicineBitmap = imageUri?.let { loadScaledBitmap(context, it) }
        if (medicineBitmap != null) {
            builder.setLargeIcon(medicineBitmap)
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(medicineBitmap)
                    // Hide the thumbnail in the large-icon slot when expanded
                    // so the big picture fills the space cleanly.
                    .bigLargeIcon(null as Bitmap?)
                    .setBigContentTitle(context.getString(R.string.alarm_title))
                    .setSummaryText(contentText)
            )
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(reminderId, builder.build())
    }

    fun cancelAlarmNotification(context: Context, reminderId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(reminderId)
    }

    fun showCompletedNotification(context: Context, reminderId: Int, medicineName: String) {
        val mainIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context, reminderId + COMPLETED_NOTIFICATION_ID_OFFSET, mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val notification = NotificationCompat.Builder(context, COMPLETED_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_medicine)
            .setContentTitle(context.getString(R.string.notification_completed_title))
            .setContentText(context.getString(R.string.notification_completed_body, medicineName))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(COMPLETED_NOTIFICATION_ID_OFFSET + reminderId, notification)
    }

    /**
     * Loads the image from a file:// URI and scales it down to avoid OOM.
     * Max dimension is capped at 1024px — enough for BigPictureStyle.
     */
    private fun loadScaledBitmap(context: Context, uriString: String): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)

            // First pass: read dimensions only
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, options) }

            // Calculate sample size to keep max dimension ≤ 1024px
            options.inSampleSize = calculateInSampleSize(options, 1024, 1024)
            options.inJustDecodeBounds = false

            openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (e: Exception) {
            null
        }
    }

    private fun openStream(context: Context, uri: Uri) =
        try {
            context.contentResolver.openInputStream(uri)
                ?: uri.path?.let { File(it).inputStream() }
        } catch (e: Exception) {
            null
        }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val (height, width) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
