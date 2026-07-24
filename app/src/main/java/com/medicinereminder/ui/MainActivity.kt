package com.medicinereminder.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.medicinereminder.R
import com.medicinereminder.adapter.ReminderAdapter
import com.medicinereminder.alarm.AlarmScheduler
import com.medicinereminder.data.Reminder
import com.medicinereminder.databinding.ActivityMainBinding

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: ReminderViewModel
    private lateinit var activeAdapter: ReminderAdapter
    private lateinit var completedAdapter: ReminderAdapter
    private var showAllCompleted = false
    private var allCompletedReminders: List<Reminder> = emptyList()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled silently */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyTopInsetPadding(binding.appBarLayout)
        applyBottomInsetMargin(binding.fabAddReminder)

        // Restore expanded state that survives recreate() (language toggle, rotation)
        showAllCompleted = savedInstanceState?.getBoolean("show_all_completed", false) ?: false

        viewModel = ViewModelProvider(this)[ReminderViewModel::class.java]

        setupToolbar()
        setupRecyclerViews()
        setupObservers()
        setupFab()
        setupShowMore()
        requestRequiredPermissions()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("show_all_completed", showAllCompleted)
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        binding.tvAppTitle.text = getString(R.string.app_name)

        val prefs = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val currentLang = prefs.getString("language", "en") ?: "en"
        binding.btnLanguageToggle.text = if (currentLang == "en") "हिंदी" else "ENG"

        binding.btnLanguageToggle.setOnClickListener {
            val newLang = if (currentLang == "en") "hi" else "en"
            prefs.edit().putString("language", newLang).apply()
            recreate()
        }
    }

    private fun setupRecyclerViews() {
        activeAdapter = ReminderAdapter(
            showEditButton = true,
            onEdit = { reminder -> openEditReminder(reminder) },
            onDelete = { reminder -> confirmDelete(reminder) }
        )
        completedAdapter = ReminderAdapter(
            showEditButton = false,
            onDelete = { reminder -> confirmDelete(reminder) }
        )

        binding.rvActiveReminders.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = activeAdapter
        }

        binding.rvCompletedReminders.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = completedAdapter
        }
    }

    private fun setupObservers() {
        viewModel.activeReminders.observe(this) { reminders ->
            activeAdapter.submitList(reminders)
            binding.tvNoActive.visibility = if (reminders.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.completedReminders.observe(this) { reminders ->
            allCompletedReminders = reminders
            renderCompletedSection()
        }
    }

    private fun renderCompletedSection() {
        val total = allCompletedReminders.size
        binding.tvNoCompleted.visibility = if (total == 0) View.VISIBLE else View.GONE

        val displayList = if (showAllCompleted || total <= 10) allCompletedReminders
                          else allCompletedReminders.take(10)
        completedAdapter.submitList(displayList)

        // "Show More" button: visible only when collapsed and there are more than 10
        binding.btnShowMore.visibility =
            if (!showAllCompleted && total > 10) View.VISIBLE else View.GONE

        // Bottom note: visible once expanded or when all fit in the first page
        binding.tvMaxNote.visibility =
            if (total > 0 && (showAllCompleted || total <= 10)) View.VISIBLE else View.GONE
    }

    private fun openEditReminder(reminder: Reminder) {
        val intent = Intent(this, CreateReminderActivity::class.java)
        intent.putExtra("reminder_id", reminder.id)
        startActivity(intent)
    }

    private fun setupShowMore() {
        binding.btnShowMore.setOnClickListener {
            showAllCompleted = true
            renderCompletedSection()
        }
    }

    private fun setupFab() {
        binding.fabAddReminder.setOnClickListener {
            startActivity(Intent(this, CreateReminderActivity::class.java))
        }
    }

    private fun confirmDelete(reminder: Reminder) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.delete_title))
            .setMessage(getString(R.string.delete_message, reminder.name))
            .setPositiveButton(getString(R.string.btn_delete)) { _, _ ->
                viewModel.deleteReminder(reminder) {
                    if (!reminder.isCompleted) {
                        AlarmScheduler.cancelAlarm(this, reminder)
                    }
                    runOnUiThread {
                        Toast.makeText(this, getString(R.string.deleted_success), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    private fun requestRequiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.permission_alarm_title))
                    .setMessage(getString(R.string.permission_alarm_message))
                    .setPositiveButton(getString(R.string.btn_settings)) { _, _ ->
                        startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                    }
                    .setNegativeButton(getString(R.string.btn_later), null)
                    .show()
            }
        }
    }
}
