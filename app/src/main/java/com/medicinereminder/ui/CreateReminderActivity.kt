package com.medicinereminder.ui

import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.medicinereminder.R
import com.medicinereminder.alarm.AlarmScheduler
import com.medicinereminder.data.Reminder
import com.medicinereminder.databinding.ActivityCreateReminderBinding
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

class CreateReminderActivity : BaseActivity() {

    private lateinit var binding: ActivityCreateReminderBinding
    private lateinit var viewModel: ReminderViewModel

    private var editReminderId: Int = -1
    private var selectedHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    private var selectedMinute: Int = Calendar.getInstance().get(Calendar.MINUTE)
    private var selectedImageUri: String? = null

    private val isEditMode get() = editReminderId != -1

    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri ?: return@registerForActivityResult
        // Copying to internal storage can be several MB — do it off the main thread
        lifecycleScope.launch(Dispatchers.IO) {
            val savedUri = copyImageToInternalStorage(uri)
            withContext(Dispatchers.Main) {
                if (savedUri != null) {
                    selectedImageUri = savedUri.toString()
                    binding.ivMedicinePreview.setImageURI(savedUri)
                    binding.tvImageHint.text = getString(R.string.image_selected)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateReminderBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyTopInsetPadding(binding.appBarLayout)
        applyBottomInsetPadding(binding.scrollContent)

        viewModel = ViewModelProvider(this)[ReminderViewModel::class.java]
        editReminderId = intent.getIntExtra("reminder_id", -1)

        setupToolbar()
        setupTimePicker()
        setupImagePicker()
        setupSaveButton()
        updateTimeDisplay()

        if (isEditMode) {
            // Disable Save until the existing reminder data has been loaded,
            // otherwise a quick tap saves with null imageUri, wiping the photo.
            binding.btnSave.isEnabled = false
            loadExistingReminder()
        }
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = if (isEditMode)
            getString(R.string.edit_reminder_title)
        else
            getString(R.string.create_reminder_title)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnSave.text = if (isEditMode)
            getString(R.string.btn_update)
        else
            getString(R.string.btn_save)
    }

    private fun loadExistingReminder() {
        viewModel.getReminderById(editReminderId) { reminder ->
            reminder ?: return@getReminderById
            runOnUiThread {
                binding.etMedicineName.setText(reminder.name)
                selectedHour = reminder.timeHour
                selectedMinute = reminder.timeMinute
                updateTimeDisplay()
                binding.etPlace.setText(reminder.place ?: "")
                binding.rbRegular.isChecked = reminder.isRegular
                binding.rbOneTime.isChecked = !reminder.isRegular

                if (!reminder.imageUri.isNullOrEmpty()) {
                    selectedImageUri = reminder.imageUri
                    try {
                        binding.ivMedicinePreview.setImageURI(Uri.parse(reminder.imageUri))
                        binding.tvImageHint.text = getString(R.string.image_selected)
                    } catch (e: Exception) {
                        // image file may have been deleted — imageUri stays null
                    }
                }

                // Data is ready — allow the user to save
                binding.btnSave.isEnabled = true
            }
        }
    }

    private fun setupTimePicker() {
        binding.btnSelectTime.setOnClickListener {
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    selectedHour = hour
                    selectedMinute = minute
                    updateTimeDisplay()
                },
                selectedHour,
                selectedMinute,
                true
            ).show()
        }
    }

    private fun updateTimeDisplay() {
        binding.tvSelectedTime.text = String.format(
            Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute
        )
    }

    private fun setupImagePicker() {
        binding.btnSelectImage.setOnClickListener {
            imagePickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    private fun setupSaveButton() {
        binding.btnSave.setOnClickListener {
            if (isEditMode) updateReminder() else saveReminder()
        }
    }

    private fun saveReminder() {
        val name = binding.etMedicineName.text.toString().trim()
        if (name.isEmpty()) {
            binding.etMedicineName.error = getString(R.string.error_name_required)
            binding.etMedicineName.requestFocus()
            return
        }

        val place = binding.etPlace.text.toString().trim().takeIf { it.isNotEmpty() }
        val isRegular = binding.rbRegular.isChecked

        val reminder = Reminder(
            name = name,
            timeHour = selectedHour,
            timeMinute = selectedMinute,
            imageUri = selectedImageUri,
            place = place,
            isRegular = isRegular,
            isCompleted = false,
            nextAlarmTime = AlarmScheduler.getNextAlarmTime(selectedHour, selectedMinute)
        )

        viewModel.insertReminder(reminder) { insertedId ->
            val saved = reminder.copy(id = insertedId.toInt())
            AlarmScheduler.scheduleAlarm(this, saved)
            runOnUiThread {
                Toast.makeText(this, getString(R.string.reminder_saved, name), Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun updateReminder() {
        val name = binding.etMedicineName.text.toString().trim()
        if (name.isEmpty()) {
            binding.etMedicineName.error = getString(R.string.error_name_required)
            binding.etMedicineName.requestFocus()
            return
        }

        val place = binding.etPlace.text.toString().trim().takeIf { it.isNotEmpty() }
        val isRegular = binding.rbRegular.isChecked

        val updated = Reminder(
            id = editReminderId,
            name = name,
            timeHour = selectedHour,
            timeMinute = selectedMinute,
            imageUri = selectedImageUri,
            place = place,
            isRegular = isRegular,
            isCompleted = false,
            nextAlarmTime = AlarmScheduler.getNextAlarmTime(selectedHour, selectedMinute)
        )

        // Cancel old alarm before saving, then reschedule with new time
        AlarmScheduler.cancelAlarm(this, updated)

        viewModel.updateReminder(updated) {
            AlarmScheduler.scheduleAlarm(this, updated)
            runOnUiThread {
                Toast.makeText(this, getString(R.string.reminder_saved, name), Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun copyImageToInternalStorage(uri: Uri): Uri? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val file = File(filesDir, "medicine_${System.currentTimeMillis()}.jpg")
            val outputStream = FileOutputStream(file)
            inputStream.copyTo(outputStream)
            inputStream.close()
            outputStream.close()
            Uri.fromFile(file)
        } catch (e: Exception) {
            null
        }
    }
}
