package com.medicinereminder.data

import androidx.lifecycle.LiveData

class ReminderRepository(private val dao: ReminderDao) {

    val activeReminders: LiveData<List<Reminder>> = dao.getActiveReminders()
    val completedReminders: LiveData<List<Reminder>> = dao.getCompletedReminders()

    suspend fun insert(reminder: Reminder): Long = dao.insertReminder(reminder)
    suspend fun update(reminder: Reminder) = dao.updateReminder(reminder)
    suspend fun delete(reminder: Reminder) = dao.deleteReminder(reminder)
    suspend fun markCompleted(id: Int) = dao.markCompleted(id)
    suspend fun getReminderById(id: Int): Reminder? = dao.getReminderById(id)
    suspend fun getActiveRemindersSync(): List<Reminder> = dao.getActiveRemindersSync()
    suspend fun updateNextAlarmTime(id: Int, nextTime: Long) = dao.updateNextAlarmTime(id, nextTime)
    suspend fun pruneOldCompleted() = dao.pruneOldCompleted()
    suspend fun getCompletedCount(): Int = dao.getCompletedCount()
}
