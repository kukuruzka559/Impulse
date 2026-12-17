package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.databinding.FragmentCreateGroupDetailsBinding
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.launch

class CreateGroupDetailsFragment :
    Fragment(R.layout.fragment_create_group_details) {

    private val viewModel: ChatViewModel by viewModels()

    private var _binding: FragmentCreateGroupDetailsBinding? = null
    private val binding get() = _binding!!

    private var selectedNames = arrayListOf<String>()
    private var selectedIds = longArrayOf()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentCreateGroupDetailsBinding.bind(view)

        selectedNames =
            arguments?.getStringArrayList("selectedContactNames")
                ?: arrayListOf()
        selectedIds = arguments?.getLongArray("selectedContactIds") ?: longArrayOf()

        binding.selectedMembers.text =
            "Участников: ${selectedNames.size}"

        binding.backButton.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.cancelButton.setOnClickListener {
            findNavController().popBackStack(
                R.id.chatFragment,
                false
            )
        }

        binding.createButton.setOnClickListener {

            val title = binding.groupNameInput.text
                .toString()
                .trim()

            val description = binding.groupDescriptionInput.text
                .toString()
                .trim()

            if (title.isBlank()) {
                binding.groupNameInput.error = "Введите название"
                return@setOnClickListener
            }

            viewModel.createGroup(title, description, selectedIds.toList())
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.createdChat.collect { state ->
                    when (state) {
                        is ScreenState.Success -> findNavController().popBackStack(R.id.chatFragment, false)
                        is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        else -> Unit
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
