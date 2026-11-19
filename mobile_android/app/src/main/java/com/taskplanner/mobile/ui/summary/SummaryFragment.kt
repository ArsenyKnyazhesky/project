package com.taskplanner.mobile.ui.summary

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.taskplanner.mobile.R
import com.taskplanner.mobile.databinding.FragmentSummaryBinding
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class SummaryFragment : Fragment() {

    private var _binding: FragmentSummaryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SummaryViewModel by viewModel()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSummaryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupObservers()
        setupToolbar()
    }

    private fun setupToolbar() {
        (activity as? androidx.appcompat.app.AppCompatActivity)?.setSupportActionBar(binding.toolbar)
        binding.toolbar.title = getString(R.string.summary)
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.localSummaryFlow.collect { summary ->
                        binding.tvTotalTasks.text = summary.total.toString()
                        binding.tvTodoCount.text = summary.todo.toString()
                        binding.tvInProgressCount.text = summary.inProgress.toString()
                        binding.tvDoneCount.text = summary.done.toString()
                        binding.tvArchivedCount.text = summary.archived.toString()
                        binding.tvOverdueCount.text = summary.overdue.toString()
                        binding.tvDueThisWeekCount.text = summary.dueThisWeek.toString()
                        binding.tvSummaryText.text = summary.getSummaryText()
                    }
                }
                launch {
                    viewModel.isLoading.collect { isLoading ->
                        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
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
                launch {
                    viewModel.analyticsSummary.collect { analytics ->
                        analytics?.let { bindAnalytics(it) }
                    }
                }
            }
        }

        val projectId = arguments?.getLong("projectId", -1L) ?: -1L
        viewModel.setSelectedProject(if (projectId > 0) projectId else null)
        viewModel.loadAnalytics()
    }

    private fun bindAnalytics(analytics: com.taskplanner.mobile.data.remote.model.AnalyticsSummary) {
        val statusText = analytics.byStatus.entries.joinToString(", ") { "${it.key}: ${it.value}" }
        val priorityText = analytics.byPriority.entries.joinToString(", ") { "${it.key}: ${it.value}" }
        val activityText = analytics.dailyActivity
            .takeLast(7)
            .joinToString(", ") { "${it.date}: ${it.count}" }

        binding.tvStatusBreakdown.text = statusText.ifBlank { getString(R.string.no_analytics_data) }
        binding.tvPriorityBreakdown.text = priorityText.ifBlank { getString(R.string.no_analytics_data) }
        binding.tvDailyActivity.text = activityText.ifBlank { getString(R.string.no_analytics_data) }

        binding.tvSummaryText.text = buildString {
            append("Всего задач: ${analytics.totalTasks}")
            append(", просрочено: ${analytics.overdueCount}")
            append(", на этой неделе: ${analytics.dueThisWeek}")
            if (statusText.isNotBlank()) append("\nПо статусам: $statusText")
            if (priorityText.isNotBlank()) append("\nПо приоритетам: $priorityText")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}