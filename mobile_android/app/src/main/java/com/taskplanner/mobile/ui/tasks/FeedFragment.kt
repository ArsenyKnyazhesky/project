package com.taskplanner.mobile.ui.tasks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.taskplanner.mobile.R
import com.taskplanner.mobile.data.local.ProjectEntity
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.data.remote.TokenStorage
import com.taskplanner.mobile.data.remote.model.TaskStatus
import com.taskplanner.mobile.databinding.FragmentFeedBinding
import com.taskplanner.mobile.ui.auth.LoginActivity
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class FeedFragment : Fragment() {

    private var _binding: FragmentFeedBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TasksViewModel by viewModel()
    private val tokenStorage: TokenStorage by inject()

    private val adapter = TasksAdapter(
        onTaskClick = { task -> navigateToDetail(task) },
        onStatusChange = { task, newStatus ->
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.updateTaskStatus(task.id, newStatus)
            }
        },
        onDelete = { task -> confirmDelete(task) }
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFeedBinding.inflate(inflater, container, false)
        setHasOptionsMenu(true)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupToolbar()
        setupRecyclerView()
        setupObservers()
        setupSwipeRefresh()
        setupSearchView()
        setupProjectSelector()
        setupFab()
        viewModel.refreshFromServer()
    }

    private fun setupToolbar() {
        (activity as? androidx.appcompat.app.AppCompatActivity)?.setSupportActionBar(binding.toolbar)
    }

    private fun setupRecyclerView() {
        binding.tasksRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.tasksRecyclerView.adapter = adapter
        binding.tasksRecyclerView.setHasFixedSize(true)
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.tasksFlow.collect { tasks ->
                        adapter.submitList(tasks)
                        binding.emptyStateText.visibility = if (tasks.isEmpty()) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.isLoading.collect { isLoading ->
                        binding.swipeRefreshLayout.isRefreshing = isLoading
                    }
                }
                launch {
                    viewModel.error.collect { error ->
                        error?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show() }
                    }
                }
                launch { viewModel.todoCountFlow.collect { binding.todoCount.text = it.toString() } }
                launch { viewModel.inProgressCountFlow.collect { binding.inProgressCount.text = it.toString() } }
                launch { viewModel.doneCountFlow.collect { binding.doneCount.text = it.toString() } }
                launch { viewModel.overdueCountFlow.collect { binding.overdueCount.text = it.toString() } }
            }
        }
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefreshLayout.setOnRefreshListener {
            viewModel.refreshFromServer()
        }
    }

    private fun setupSearchView() {
        binding.searchView.setOnQueryTextListener(object : androidx.appcompat.widget.SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.setSearchQuery(query ?: "")
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setSearchQuery(newText ?: "")
                return true
            }
        })

        binding.searchView.setOnCloseListener {
            viewModel.setSearchQuery("")
            false
        }
    }

    private fun setupProjectSelector() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.projectsFlow.collect { projects ->
                    val titles = projects.map { it.title }
                    val spinnerAdapter = ArrayAdapter(
                        requireContext(),
                        R.layout.spinner_item_project,
                        titles
                    ).also { it.setDropDownViewResource(R.layout.spinner_dropdown_item_project) }

                    val currentSelectedId = viewModel.selectedProjectId.value
                    val selectedIndex = projects.indexOfFirst { it.id == currentSelectedId }
                        .takeIf { it >= 0 } ?: 0

                    binding.projectSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                            projects.getOrNull(position)?.let { viewModel.setSelectedProject(it.id) }
                        }

                        override fun onNothingSelected(parent: AdapterView<*>?) {
                            viewModel.setSelectedProject(null)
                        }
                    }

                    binding.projectSpinner.adapter = spinnerAdapter
                    if (projects.isNotEmpty()) {
                        binding.projectSpinner.setSelection(selectedIndex, false)
                        viewModel.setSelectedProject(projects[selectedIndex].id)
                    } else {
                        viewModel.setSelectedProject(null)
                    }
                }
            }
        }
    }

    private fun setupFab() {
        binding.fabAddTask.setOnClickListener {
            navigateToEdit(null)
        }
    }

    private fun navigateToDetail(task: TaskEntity) {
        findNavController().navigate(
            R.id.actionFeedFragmentToTaskDetailFragment,
            bundleOf("taskId" to task.id)
        )
    }

    private fun navigateToEdit(task: TaskEntity?) {
        findNavController().navigate(
            R.id.actionFeedFragmentToTaskEditFragment,
            bundleOf(
                "taskId" to (task?.id ?: -1L),
                "projectId" to (task?.projectId ?: viewModel.selectedProjectId.value ?: -1L)
            )
        )
    }

    private fun confirmDelete(task: TaskEntity) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(R.string.delete_task_title)
            .setMessage(getString(R.string.delete_task_message, task.title))
            .setPositiveButton(R.string.delete) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    viewModel.deleteTask(task.id)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.menu_feed, menu)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_projects -> {
                findNavController().navigate(R.id.actionFeedFragmentToProjectsFragment)
                true
            }
            R.id.action_filter -> {
                showFilterDialog()
                true
            }
            R.id.action_sync -> {
                viewModel.refreshFromServer()
                true
            }
            R.id.action_logout -> {
                viewLifecycleOwner.lifecycleScope.launch {
                    tokenStorage.clearTokens()
                    val intent = android.content.Intent(requireContext(), LoginActivity::class.java)
                    intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showFilterDialog() {
        val statuses = arrayOfNulls<TaskStatus>(5)
        statuses[0] = null
        statuses[1] = TaskStatus.TODO
        statuses[2] = TaskStatus.IN_PROGRESS
        statuses[3] = TaskStatus.DONE
        statuses[4] = TaskStatus.ARCHIVED

        val labels = arrayOf("Все", "К выполнению", "В работе", "Выполнено", "В архиве")
        val currentFilter = viewModel.filterStatus.value
        val checkedIndex = statuses.indexOf(currentFilter).coerceAtLeast(0)

        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(R.string.filter_by_status)
            .setSingleChoiceItems(labels, checkedIndex) { _, which ->
                viewModel.setFilterStatus(statuses[which])
            }
            .setPositiveButton(R.string.ok, null)
            .setNegativeButton(R.string.cancel) { _, _ ->
                // Восстанавливаем предыдущий выбор
                viewModel.setFilterStatus(currentFilter)
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}