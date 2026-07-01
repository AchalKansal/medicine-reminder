package com.medicinereminder.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val timeHour: Int,
    val timeMinute: Int,
    val imageUri: String? = null,
    val place: String? = null,
    val isRegular: Boolean = false,
    val isCompleted: Boolean = false,
    val nextAlarmTime: Long = 0L
)
