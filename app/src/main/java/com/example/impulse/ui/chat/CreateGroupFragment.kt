package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.ui.chat.adapter.ContactAdapter
import com.example.impulse.databinding.FragmentCreateGroupBinding

class CreateGroupFragment : Fragment(R.layout.fragment_create_group) {

    private var _binding: FragmentCreateGroupBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ContactAdapter
    private val viewModel: ChatViewModel by viewModels()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentCreateGroupBinding.bind(view)

        adapter = ContactAdapter(
            viewModel.getContacts(),
            selectionMode = true
        ) { _, _ ->
            binding.selectedCount.text =
                "Выбрано: ${adapter.getSelectedContacts().size}"
        }

        binding.contactsRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.contactsRecyclerView.adapter = adapter

        binding.backButton.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.nextButton.setOnClickListener {

            val selectedContacts = adapter.getSelectedContacts()

            if (selectedContacts.isEmpty()) {
                return@setOnClickListener
            }

            val bundle = Bundle().apply {
                putStringArrayList(
                    "selectedContactNames",
                    ArrayList(selectedContacts.map { it.name })
                )
            }

            findNavController().navigate(
                R.id.action_createGroupFragment_to_createGroupDetailsFragment,
                bundle
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
