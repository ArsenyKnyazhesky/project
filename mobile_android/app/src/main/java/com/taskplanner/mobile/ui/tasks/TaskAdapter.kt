package com.taskplanner.mobile.ui.tasks

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.taskplanner.mobile.R
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.remote.model.TaskPriority
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.databinding.ItemTaskBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TasksAdapter(
    private val onTaskClick: (TaskEntity) -> Unit,
    private val onStatusChange: (TaskEntity, TaskStatus) -> Unit,
    private val onDelete: (TaskEntity) -> Unit
) : ListAdapter<TaskEntity, TasksAdapter.TaskViewHolder>(TaskDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TaskViewHolder(private val binding: ItemTaskBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(task: TaskEntity) {
            binding.taskTitle.text = task.title
            binding.taskDescription.text = task.description ?: ""
            binding.taskDescription.visibility = if (task.description.isNullOrBlank()) View.GONE else View.VISIBLE

            // Статус с цветом
            binding.taskStatusChip.text = task.status.toString()
            binding.taskStatusChip.setChipBackgroundColorResource(
                when (task.status) {
                    TaskStatus.TODO -> R.color.status_todo_bg
                    TaskStatus.IN_PROGRESS -> R.color.status_in_progress_bg
                    TaskStatus.DONE -> R.color.status_done_bg
                    TaskStatus.ARCHIVED -> R.color.status_archived_bg
                }
            )

            // Приоритет
            val priorityIcon = when (task.priority) {
                TaskPriority.HIGH -> R.drawable.ic_priority_high
                TaskPriority.MEDIUM -> R.drawable.ic_priority_medium
                TaskPriority.LOW -> R.drawable.ic_priority_low
            }
            binding.taskPriorityIcon.setImageResource(priorityIcon)
            binding.taskPriorityIcon.contentDescription = task.priority.toString()

            // Дедлайн
            task.dueDate?.let { dueDate ->
                val format = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                binding.taskDueDate.text = format.format(Date(dueDate))
                binding.taskDueDate.visibility = View.VISIBLE

                val now = System.currentTimeMillis()
                if (dueDate < now && task.status != TaskStatus.DONE && task.status != TaskStatus.ARCHIVED) {
                    binding.taskDueDate.setTextColor(binding.root.context.getColor(R.color.error))
                    binding.overdueIndicator.visibility = View.VISIBLE
                } else {
                    binding.taskDueDate.setTextColor(binding.root.context.getColor(R.color.onSurfaceVariant))
                    binding.overdueIndicator.visibility = View.GONE
                }
            } ?: run {
                binding.taskDueDate.visibility = View.GONE
                binding.overdueIndicator.visibility = View.GONE
            }

            // Категория (если есть)
            // binding.taskCategory.text = task.category?.name ?: ""
            // binding.taskCategory.visibility = if (task.category != null) View.VISIBLE else View.GONE

            // Клики
            binding.root.setOnClickListener { onTaskClick(task) }
            
            binding.taskStatusChip.setOnClickListener {
                // Циклическое переключение статуса
                val nextStatus = when (task.status) {
                    TaskStatus.TODO -> TaskStatus.IN_PROGRESS
                    TaskStatus.IN_PROGRESS -> TaskStatus.DONE
                    TaskStatus.DONE -> TaskStatus.ARCHIVED
                    TaskStatus.ARCHIVED -> TaskStatus.TODO
                }
                onStatusChange(task, nextStatus)
            }

            binding.deleteButton.setOnClickListener { onDelete(task) }
        }
    }

    class TaskDiffCallback : DiffUtil.ItemCallback<TaskEntity>() {
        override fun areItemsTheSame(oldItem: TaskEntity, newItem: TaskEntity): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: TaskEntity, newItem: TaskEntity): Boolean {
            return oldItem == newItem
        }
    }
}