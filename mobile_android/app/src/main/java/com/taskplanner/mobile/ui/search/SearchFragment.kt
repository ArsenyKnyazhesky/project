package com.taskplanner.mobile.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.taskplanner.mobile.R
import com.taskplanner.mobile.data.local.TaskEntity
import com.taskplanner.mobile.databinding.FragmentSearchBinding
import com.taskplanner.mobile.ui.tasks.TasksAdapter
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SearchViewModel by viewModel()
    private val adapter = TasksAdapter(
        onTaskClick = { task -> navigateToDetail(task) },
        onStatusChange = { task, newStatus ->
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.updateTaskStatus(task.id, newStatus)
            }
        },
        onDelete = { task ->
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
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSearchView()
        setupObservers()
    }

    private fun setupRecyclerView() {
        binding.searchResultsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.searchResultsRecyclerView.adapter = adapter
        binding.searchResultsRecyclerView.setHasFixedSize(true)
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
            viewModel.clearSearch()
            false
        }

        // Фокус на поиске при открытии
        binding.searchView.requestFocus()
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.searchResultsFlow.collect { tasks ->
                        adapter.submitList(tasks)
                        binding.emptyStateText.visibility = if (tasks.isEmpty()) View.VISIBLE else View.GONE
                        binding.resultsCountText.text = getString(R.string.search_results_count, tasks.size)
                    }
                }
                launch {
                    viewModel.isSearching.collect { isSearching ->
                        binding.searchProgressBar.visibility = if (isSearching) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.error.collect { error ->
                        error?.let {
                            com.google.android.material.snackbar.Snackbar
                                .make(binding.root, it, com.google.android.material.snackbar.Snackbar.LENGTH_LONG)
                                .show()
                        }
                    }
                }
            }
        }
    }

    private fun navigateToDetail(task: TaskEntity) {
        findNavController().navigate(
            R.id.actionSearchFragmentToTaskDetailFragment,
            bundleOf("taskId" to task.id)
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}