package com.taskplanner.mobile.ui.tasks

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.taskplanner.mobile.R
import com.taskplanner.mobile.data.local.CategoryEntity
import com.taskplanner.mobile.data.local.ProjectEntity
import com.taskplanner.mobile.data.local.UserEntity
import com.taskplanner.mobile.data.remote.model.TaskPriority
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.databinding.FragmentTaskEditBinding
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import java.util.Calendar
import java.util.Locale

class TaskEditFragment : Fragment() {

    private var _binding: FragmentTaskEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TaskEditViewModel by viewModel()
    private var isNewTask = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTaskEditBinding.inflate(inflater, container, false)
        setHasOptionsMenu(true)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Определяем режим: редактирование или создание
        arguments?.let {
            val taskId = it.getLong("taskId", -1L)
            if (taskId != -1L) {
                viewModel.loadTask(taskId)
            } else {
                val projectId = it.getLong("projectId", -1L)
                if (projectId != -1L) {
                    viewModel.createNewTask(projectId)
                    isNewTask = true
                }
            }
        }

        setupToolbar()
        setupObservers()
        setupForm()
        setupDropdowns()
        setupDateTimePicker()
        setupTextWatchers()
        setupTagsSelection()
    }

    private fun setupToolbar() {
        (activity as? androidx.appcompat.app.AppCompatActivity)?.setSupportActionBar(binding.toolbar)
        (activity as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { 
            if (hasUnsavedChanges()) {
                showDiscardDialog()
            } else {
                findNavController().navigateUp()
            }
        }
        binding.toolbar.title = if (isNewTask) getString(R.string.new_task) else getString(R.string.edit_task)
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.isLoading.collect { isLoading ->
                        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
                        binding.saveButton.isEnabled = !isLoading
                        binding.scrollView.alpha = if (isLoading) 0.5f else 1f
                    }
                }
                launch {
                    viewModel.error.collect { error ->
                        error?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show() }
                    }
                }
                launch {
                    viewModel.title.collect { title ->
                        if (binding.titleEditText.text.toString() != title) {
                            binding.titleEditText.setText(title)
                        }
                    }
                }
                launch {
                    viewModel.description.collect { description ->
                        if (binding.descriptionEditText.text.toString() != description) {
                            binding.descriptionEditText.setText(description)
                        }
                    }
                }
                launch {
                    viewModel.status.collect { status ->
                        binding.statusSpinner.setText(status.toString(), false)
                    }
                }
                launch {
                    viewModel.priority.collect { priority ->
                        binding.prioritySpinner.setText(priority.toString(), false)
                    }
                }
                launch {
                    viewModel.dueDate.collect { updateDueDateDisplay() }
                }
                launch {
                    combine(viewModel.title, viewModel.projectId, viewModel.isLoading) { title, projectId, loading ->
                        title.isNotBlank() && projectId != null && !loading
                    }.collect { isValid ->
                        binding.saveButton.isEnabled = isValid
                    }
                }
            }
        }
    }

    private fun setupForm() {
        // Title
        binding.titleEditText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                viewModel.setTitle(s.toString())
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // Description
        binding.descriptionEditText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                viewModel.setDescription(s.toString())
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun setupDropdowns() {
        // Status dropdown
        val statusAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            TaskStatus.values()
        )
        binding.statusSpinner.setAdapter(statusAdapter)
        binding.statusSpinner.setOnItemClickListener { _, _, position, _ ->
            TaskStatus.values().getOrNull(position)?.let { viewModel.setStatus(it) }
        }

        // Priority dropdown
        val priorityAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            TaskPriority.values()
        )
        binding.prioritySpinner.setAdapter(priorityAdapter)
        binding.prioritySpinner.setOnItemClickListener { _, _, position, _ ->
            TaskPriority.values().getOrNull(position)?.let { viewModel.setPriority(it) }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.projectsFlow.collect { projects ->
                        val projectAdapter = ArrayAdapter(
                            requireContext(),
                            android.R.layout.simple_spinner_dropdown_item,
                            projects.map { it.title }
                        )
                        binding.projectSpinner.setAdapter(projectAdapter)
                        binding.projectSpinner.setOnItemClickListener { _, _, position, _ ->
                            projects.getOrNull(position)?.let { viewModel.setProjectId(it.id) }
                        }

                        viewModel.projectId.value?.let { selectedId ->
                            val position = projects.indexOfFirst { it.id == selectedId }
                            if (position >= 0) {
                                binding.projectSpinner.setText(projects[position].title, false)
                            }
                        }
                    }
                }

                launch {
                    viewModel.categoriesFlow.collect { categories ->
                        val categoryAdapter = ArrayAdapter(
                            requireContext(),
                            android.R.layout.simple_spinner_dropdown_item,
                            categories.map { it.name }
                        )
                        binding.categorySpinner.setAdapter(categoryAdapter)
                        binding.categorySpinner.setOnItemClickListener { _, _, position, _ ->
                            categories.getOrNull(position)?.let { viewModel.setCategoryId(it.id) }
                        }

                        viewModel.categoryId.value?.let { selectedId ->
                            val position = categories.indexOfFirst { it.id == selectedId }
                            if (position >= 0) {
                                binding.categorySpinner.setText(categories[position].name, false)
                            }
                        }
                    }
                }

                launch {
                    viewModel.usersFlow.collect { users ->
                        val userAdapter = ArrayAdapter(
                            requireContext(),
                            android.R.layout.simple_spinner_dropdown_item,
                            users.map { it.getDisplayName() }
                        )
                        binding.assigneeSpinner.setAdapter(userAdapter)
                        binding.assigneeSpinner.setOnItemClickListener { _, _, position, _ ->
                            users.getOrNull(position)?.let { viewModel.setAssigneeId(it.id) }
                        }

                        viewModel.assigneeId.value?.let { selectedId ->
                            val position = users.indexOfFirst { it.id == selectedId }
                            if (position >= 0) {
                                binding.assigneeSpinner.setText(users[position].getDisplayName(), false)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun setupTagsSelection() {
        binding.tagsLayout.visibility = View.VISIBLE
        binding.addTagButton.setOnClickListener {
            showTagsSelectionDialog()
        }
    }

    private fun showTagsSelectionDialog() {
        viewLifecycleOwner.lifecycleScope.launch {
            val tags = try {
                viewModel.tagsFlow.first()
            } catch (e: Exception) {
                emptyList()
            }
            if (tags.isEmpty()) {
                Toast.makeText(requireContext(), "Теги не найдены", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val selected = viewModel.selectedTags.value.toMutableSet()
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Выберите теги")
                .setMultiChoiceItems(
                    tags.map { it.name }.toTypedArray(),
                    BooleanArray(tags.size) { selected.contains(tags[it].id) }
                ) { _, which, isChecked ->
                    if (isChecked) selected.add(tags[which].id) else selected.remove(tags[which].id)
                }
                .setPositiveButton(R.string.ok) { _, _ ->
                    viewModel.setSelectedTags(selected.toList())
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun setupDateTimePicker() {
        binding.dueDateText.setOnClickListener {
            showDatePicker()
        }
        binding.dueDateIcon.setOnClickListener {
            showDatePicker()
        }
        binding.clearDueDate.setOnClickListener {
            viewModel.setDueDate(null)
            updateDueDateDisplay()
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        viewModel.dueDate.value?.let { calendar.timeInMillis = it }

        DatePickerDialog(requireContext(), { _, year, month, dayOfMonth ->
            calendar.set(year, month, dayOfMonth, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
            // После выбора даты показываем TimePicker
            showTimePicker(calendar)
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun showTimePicker(calendar: Calendar) {
        TimePickerDialog(requireContext(), { _, hourOfDay, minute ->
            calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
            calendar.set(Calendar.MINUTE, minute)
            viewModel.setDueDate(calendar.timeInMillis)
            updateDueDateDisplay()
        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
    }

    private fun updateDueDateDisplay() {
        viewModel.dueDate.value?.let { dueDate ->
            val format = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
            binding.dueDateText.text = format.format(java.util.Date(dueDate))
            binding.dueDateText.setTextColor(requireContext().getColor(R.color.onSurface))
            binding.clearDueDate.visibility = View.VISIBLE
        } ?: run {
            binding.dueDateText.text = getString(R.string.select_due_date)
            binding.dueDateText.setTextColor(requireContext().getColor(R.color.onSurfaceVariant))
            binding.clearDueDate.visibility = View.GONE
        }
    }

    private fun setupTextWatchers() {
        binding.saveButton.setOnClickListener {
            saveTask()
        }
    }

    private fun saveTask() {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = viewModel.saveTask()
            if (result.isSuccess) {
                Toast.makeText(
                    requireContext(),
                    if (isNewTask) R.string.task_created else R.string.task_updated,
                    Toast.LENGTH_SHORT
                ).show()
                findNavController().popBackStack()
            }
        }
    }

    private fun hasUnsavedChanges(): Boolean {
        // Простая проверка: если заголовок не пустой или есть описание
        return viewModel.title.value.isNotBlank() || viewModel.description.value.isNotBlank()
    }

    private fun showDiscardDialog() {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(R.string.discard_changes_title)
            .setMessage(R.string.discard_changes_message)
            .setPositiveButton(R.string.discard) { _, _ ->
                findNavController().navigateUp()
            }
            .setNegativeButton(R.string.keep_editing, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}