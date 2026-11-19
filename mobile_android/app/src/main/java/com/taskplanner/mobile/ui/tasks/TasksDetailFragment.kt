package com.taskplanner.mobile.ui.tasks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.taskplanner.mobile.R
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.databinding.FragmentTaskDetailBinding
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class TaskDetailFragment : Fragment() {

    private var _binding: FragmentTaskDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TaskDetailViewModel by viewModel()
    private var taskId: Long = -1

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTaskDetailBinding.inflate(inflater, container, false)
        setHasOptionsMenu(true)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Получаем taskId из аргументов
        arguments?.let { taskId = it.getLong("taskId", -1) }
        
        setupObservers()
        setupToolbar()
        loadTask()
        binding.addCommentButton.setOnClickListener { showAddCommentDialog() }
    }

    private fun showAddCommentDialog() {
        val input = EditText(requireContext()).apply { hint = getString(R.string.add_comment) }
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(R.string.add_comment)
            .setView(input)
            .setPositiveButton(R.string.ok) { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotBlank()) viewModel.addComment(taskId, text)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setupToolbar() {
        (activity as? androidx.appcompat.app.AppCompatActivity)?.setSupportActionBar(binding.toolbar)
        (activity as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.task.collect { task -> task?.let { bindTask(it) } }
                }
                launch {
                    viewModel.isLoading.collect { isLoading ->
                        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
                        binding.scrollView.visibility = if (isLoading) View.GONE else View.VISIBLE
                    }
                }
                launch {
                    viewModel.error.collect { error ->
                        error?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show() }
                    }
                }
                launch {
                    viewModel.comments.collect { comments ->
                        binding.commentsText.text = if (comments.isEmpty()) {
                            getString(R.string.no_comments_yet)
                        } else {
                            comments.joinToString("\n\n") { it.text }
                        }
                    }
                }
            }
        }
    }

    private fun loadTask() {
        if (taskId != -1L) {
            viewModel.loadTask(taskId)
        }
    }

    private fun bindTask(task: TaskEntity) {
        binding.taskTitle.text = task.title
        binding.taskDescription.text = task.description ?: ""
        binding.taskDescription.visibility = if (task.description.isNullOrBlank()) View.GONE else View.VISIBLE

        // Статус
        binding.taskStatusChip.text = task.status.value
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
            com.taskplanner.mobile.data.remote.model.TaskPriority.HIGH -> R.drawable.ic_priority_high
            com.taskplanner.mobile.data.remote.model.TaskPriority.MEDIUM -> R.drawable.ic_priority_medium
            com.taskplanner.mobile.data.remote.model.TaskPriority.LOW -> R.drawable.ic_priority_low
        }
        binding.taskPriorityIcon.setImageResource(priorityIcon)

        // Дедлайн
        task.dueDate?.let { dueDate ->
            val format = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault())
            binding.taskDueDate.text = format.format(java.util.Date(dueDate))
            binding.taskDueDate.visibility = View.VISIBLE
            binding.dueDateLabel.visibility = View.VISIBLE
        } ?: run {
            binding.taskDueDate.visibility = View.GONE
            binding.dueDateLabel.visibility = View.GONE
        }

        // Создатель / Исполнитель
        // binding.taskAssignee.text = task.assignee?.getDisplayName() ?: ""
        // binding.taskCreatedBy.text = task.createdBy?.getDisplayName() ?: ""

        // Даты создания/обновления
        val dateFormat = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault())
        binding.taskCreatedAt.text = dateFormat.format(java.util.Date(task.createdAt))
        binding.taskUpdatedAt.text = dateFormat.format(java.util.Date(task.updatedAt))

        // Кнопка быстрой смены статуса
        binding.nextStatusButton.setOnClickListener {
            val nextStatus = when (task.status) {
                TaskStatus.TODO -> TaskStatus.IN_PROGRESS
                TaskStatus.IN_PROGRESS -> TaskStatus.DONE
                TaskStatus.DONE -> TaskStatus.ARCHIVED
                TaskStatus.ARCHIVED -> TaskStatus.TODO
            }
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.updateStatus(nextStatus)
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.menu_task_detail, menu)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_edit -> {
                navigateToEdit()
                true
            }
            R.id.action_delete -> {
                confirmDelete()
                true
            }
            R.id.action_add_comment -> {
                showAddCommentDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun navigateToEdit() {
        findNavController().navigate(
            R.id.actionTaskDetailFragmentToTaskEditFragment,
            bundleOf("taskId" to taskId, "projectId" to (viewModel.task.value?.projectId ?: -1L))
        )
    }

    private fun confirmDelete() {
        val task = viewModel.task.value
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(R.string.delete_task_title)
            .setMessage(getString(R.string.delete_task_message, task?.title ?: ""))
            .setPositiveButton(R.string.delete) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    if (viewModel.deleteTask()) {
                        findNavController().popBackStack()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}