package com.taskplanner.mobile.ui.projects

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.taskplanner.mobile.R
import com.taskplanner.mobile.data.local.ProjectEntity
import com.taskplanner.mobile.databinding.ItemProjectBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ProjectsAdapter(
    private val onProjectClick: (ProjectEntity) -> Unit
) : ListAdapter<ProjectEntity, ProjectsAdapter.ProjectViewHolder>(ProjectDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProjectViewHolder {
        val binding = ItemProjectBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ProjectViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProjectViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ProjectViewHolder(private val binding: ItemProjectBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(project: ProjectEntity) {
            val context = binding.root.context

            binding.projectTitle.text = project.title

            binding.projectDescription.text = project.description ?: ""
            binding.projectDescription.visibility =
                if (project.description.isNullOrBlank()) View.GONE else View.VISIBLE

            binding.projectArchivedChip.visibility =
                if (project.isArchived) View.VISIBLE else View.GONE

            binding.projectTasksCount.text = context.getString(
                R.string.project_tasks_count,
                project.tasksCount,
                project.activeTasksCount
            )

            binding.projectMembersCount.text = context.getString(
                R.string.project_members_count,
                project.membersCount
            )
            binding.projectMembersCount.visibility =
                if (project.membersCount > 0) View.VISIBLE else View.GONE

            val format = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            binding.projectCreatedAt.text = format.format(Date(project.createdAt))

            binding.root.setOnClickListener { onProjectClick(project) }
        }
    }

    class ProjectDiffCallback : DiffUtil.ItemCallback<ProjectEntity>() {
        override fun areItemsTheSame(oldItem: ProjectEntity, newItem: ProjectEntity): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ProjectEntity, newItem: ProjectEntity): Boolean {
            return oldItem == newItem
        }
    }
}
