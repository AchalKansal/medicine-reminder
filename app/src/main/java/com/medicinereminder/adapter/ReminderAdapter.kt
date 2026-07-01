package com.medicinereminder.adapter

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.medicinereminder.R
import com.medicinereminder.data.Reminder
import java.util.Locale

class ReminderAdapter(
    private val showEditButton: Boolean = true,
    private val onEdit: (Reminder) -> Unit = {},
    private val onDelete: (Reminder) -> Unit
) : ListAdapter<Reminder, ReminderAdapter.ReminderViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReminderViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_reminder, parent, false)
        return ReminderViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReminderViewHolder, position: Int) {
        holder.bind(getItem(position), showEditButton, onEdit, onDelete)
    }

    class ReminderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvName: TextView = itemView.findViewById(R.id.tvReminderName)
        private val tvTime: TextView = itemView.findViewById(R.id.tvReminderTime)
        private val tvPlace: TextView = itemView.findViewById(R.id.tvReminderPlace)
        private val tvType: TextView = itemView.findViewById(R.id.tvReminderType)
        private val ivMedicine: ImageView = itemView.findViewById(R.id.ivMedicineImage)
        private val btnEdit: ImageButton = itemView.findViewById(R.id.btnEdit)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)

        fun bind(
            reminder: Reminder,
            showEditButton: Boolean,
            onEdit: (Reminder) -> Unit,
            onDelete: (Reminder) -> Unit
        ) {
            tvName.text = reminder.name
            tvTime.text = String.format(Locale.getDefault(), "%02d:%02d", reminder.timeHour, reminder.timeMinute)

            if (!reminder.place.isNullOrEmpty()) {
                tvPlace.visibility = View.VISIBLE
                tvPlace.text = itemView.context.getString(R.string.label_place_value, reminder.place)
            } else {
                tvPlace.visibility = View.GONE
            }

            val typeRes = if (reminder.isRegular) R.string.type_regular else R.string.type_one_time
            tvType.text = itemView.context.getString(typeRes)

            if (!reminder.imageUri.isNullOrEmpty()) {
                ivMedicine.visibility = View.VISIBLE
                try {
                    ivMedicine.setImageURI(Uri.parse(reminder.imageUri))
                } catch (e: Exception) {
                    ivMedicine.visibility = View.GONE
                }
            } else {
                ivMedicine.visibility = View.GONE
            }

            btnEdit.visibility = if (showEditButton) View.VISIBLE else View.GONE
            btnEdit.setOnClickListener { onEdit(reminder) }
            btnDelete.setOnClickListener { onDelete(reminder) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<Reminder>() {
        override fun areItemsTheSame(oldItem: Reminder, newItem: Reminder) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Reminder, newItem: Reminder) = oldItem == newItem
    }
}
