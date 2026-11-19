package com.taskplanner.mobile.ui.projects

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.taskplanner.mobile.R
import com.taskplanner.mobile.databinding.FragmentProjectEditBinding
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class ProjectEditFragment : Fragment() {

    private var _binding: FragmentProjectEditBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProjectEditViewModel by viewModel()
    private var isNewProject = true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProjectEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val projectId = arguments?.getLong("projectId", -1L) ?: -1L
        isNewProject = projectId == -1L
        if (isNewProject) {
            viewModel.createNewProject()
        } else {
            viewModel.loadProject(projectId)
        }

        setupToolbar()
        setupForm()
        setupObservers()
    }

    private fun setupToolbar() {
        (activity as? androidx.appcompat.app.AppCompatActivity)?.setSupportActionBar(binding.toolbar)
        (activity as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.title =
            if (isNewProject) getString(R.string.new_project) else getString(R.string.edit_project)
        binding.toolbar.setNavigationOnClickListener {
            if (hasUnsavedChanges()) {
                showDiscardDialog()
            } else {
                findNavController().navigateUp()
            }
        }
    }

    private fun setupForm() {
        binding.titleEditText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                viewModel.setTitle(s.toString())
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        binding.descriptionEditText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                viewModel.setDescription(s.toString())
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        binding.archivedSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setIsArchived(isChecked)
        }

        binding.saveButton.setOnClickListener {
            saveProject()
        }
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
                            binding.titleEditText.setSelection(title.length)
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
                    viewModel.isArchived.collect { isArchived ->
                        if (binding.archivedSwitch.isChecked != isArchived) {
                            binding.archivedSwitch.isChecked = isArchived
                        }
                    }
                }
                launch {
                    combine(viewModel.title, viewModel.isLoading) { title, loading ->
                        title.isNotBlank() && title.length <= ProjectEditViewModel.MAX_TITLE_LENGTH && !loading
                    }.collect { isValid ->
                        binding.saveButton.isEnabled = isValid
                    }
                }
            }
        }
    }

    private fun saveProject() {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = viewModel.saveProject()
            if (result.isSuccess) {
                Toast.makeText(
                    requireContext(),
                    if (isNewProject) R.string.project_created else R.string.project_updated,
                    Toast.LENGTH_SHORT
                ).show()
                findNavController().popBackStack()
            }
        }
    }

    private fun hasUnsavedChanges(): Boolean {
        return viewModel.title.value.isNotBlank() ||
            viewModel.description.value.isNotBlank() ||
            viewModel.isArchived.value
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
