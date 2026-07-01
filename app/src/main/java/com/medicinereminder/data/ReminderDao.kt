package com.medicinereminder.data

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE isCompleted = 0 ORDER BY timeHour ASC, timeMinute ASC")
    fun getActiveReminders(): LiveData<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 1 ORDER BY id DESC")
    fun getCompletedReminders(): LiveData<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 0")
    suspend fun getActiveRemindersSync(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminderById(id: Int): Reminder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: Reminder): Long

    @Update
    suspend fun updateReminder(reminder: Reminder)

    @Delete
    suspend fun deleteReminder(reminder: Reminder)

    @Query("UPDATE reminders SET isCompleted = 1 WHERE id = :id")
    suspend fun markCompleted(id: Int)

    @Query("UPDATE reminders SET nextAlarmTime = :nextTime WHERE id = :id")
    suspend fun updateNextAlarmTime(id: Int, nextTime: Long)

    // Keep only the 20 most-recently completed; delete the rest
    @Query("DELETE FROM reminders WHERE isCompleted = 1 AND id NOT IN (SELECT id FROM reminders WHERE isCompleted = 1 ORDER BY id DESC LIMIT 20)")
    suspend fun pruneOldCompleted()

    @Query("SELECT COUNT(*) FROM reminders WHERE isCompleted = 1")
    suspend fun getCompletedCount(): Int
}
