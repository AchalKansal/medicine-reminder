package com.medicinereminder.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.medicinereminder.data.Reminder
import com.medicinereminder.data.ReminderDatabase
import com.medicinereminder.data.ReminderRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReminderViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ReminderRepository
    val activeReminders: LiveData<List<Reminder>>
    val completedReminders: LiveData<List<Reminder>>

    init {
        val dao = ReminderDatabase.getDatabase(application).reminderDao()
        repository = ReminderRepository(dao)
        activeReminders = repository.activeReminders
        completedReminders = repository.completedReminders
    }

    fun insertReminder(reminder: Reminder, onInserted: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.insert(reminder)
            onInserted(id)
        }
    }

    fun updateReminder(reminder: Reminder, onUpdated: () -> Unit) {
        viewModelScope.launch {
            repository.update(reminder)
            onUpdated()
        }
    }

    fun deleteReminder(reminder: Reminder, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(reminder)
            onDeleted()
        }
    }

    fun markCompleted(id: Int, onDone: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.markCompleted(id)
            repository.pruneOldCompleted()
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun getReminderById(id: Int, onResult: (Reminder?) -> Unit) {
        viewModelScope.launch {
            val reminder = repository.getReminderById(id)
            onResult(reminder)
        }
    }

    fun updateNextAlarmTime(id: Int, nextTime: Long) {
        viewModelScope.launch {
            repository.updateNextAlarmTime(id, nextTime)
        }
    }
}
