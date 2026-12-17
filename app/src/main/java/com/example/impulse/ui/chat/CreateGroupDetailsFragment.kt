package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.databinding.FragmentCreateGroupDetailsBinding

class CreateGroupDetailsFragment :
    Fragment(R.layout.fragment_create_group_details) {

    private val viewModel: ChatViewModel by viewModels()

    private var _binding: FragmentCreateGroupDetailsBinding? = null
    private val binding get() = _binding!!

    private var selectedNames = arrayListOf<String>()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentCreateGroupDetailsBinding.bind(view)

        selectedNames =
            arguments?.getStringArrayList("selectedContactNames")
                ?: arrayListOf()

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

            viewModel.addGroup(title, description)

            findNavController().popBackStack(
                R.id.chatFragment,
                false
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
