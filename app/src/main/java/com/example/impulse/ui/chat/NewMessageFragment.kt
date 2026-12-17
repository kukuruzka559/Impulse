package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.ui.chat.adapter.ContactAdapter
import com.example.impulse.databinding.FragmentNewMessageBinding

class NewMessageFragment : Fragment(R.layout.fragment_new_message) {

    private var _binding: FragmentNewMessageBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChatViewModel by viewModels()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentNewMessageBinding.bind(view)

        binding.contactsRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.contactsRecyclerView.adapter =
            ContactAdapter(viewModel.getContacts()) { contact, _ ->

                val bundle = Bundle().apply {
                    putString("chatTitle", contact.name)
                }

                findNavController().navigate(
                    R.id.action_newMessageFragment_to_conversationFragment,
                    bundle
                )
            }

        binding.backButton.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.createGroupButton.setOnClickListener {
            findNavController().navigate(
                R.id.action_newMessageFragment_to_createGroupFragment
            )
        }

        binding.createContactButton.setOnClickListener {
            Toast.makeText(
                requireContext(),
                "Создание контакта пока не реализовано",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
