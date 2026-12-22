package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.databinding.FragmentNewMessageBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.chat.adapter.ContactAdapter
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

class NewMessageFragment : Fragment(R.layout.fragment_new_message) {
    private var _binding: FragmentNewMessageBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChatViewModel by viewModels()
    private lateinit var adapter: ContactAdapter
    private var searchJob: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentNewMessageBinding.bind(view)
        adapter = ContactAdapter(emptyList()) { contact, _ -> viewModel.createPrivateChat(contact.id) }
        binding.contactsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.contactsRecyclerView.adapter = adapter
        binding.backButton.setOnClickListener { findNavController().popBackStack() }
        binding.createGroupButton.setOnClickListener { findNavController().navigate(R.id.action_newMessageFragment_to_createGroupFragment) }
        binding.userSearchInput.doAfterTextChanged { text ->
            val query = text?.toString().orEmpty().trim()
            searchJob?.cancel()
            if (query.isBlank()) {
                viewModel.loadNewMessageContacts()
            } else {
                searchJob = viewLifecycleOwner.lifecycleScope.launch {
                    delay(250.milliseconds)
                    viewModel.loadNewMessageContacts(query)
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.contacts.collect { state ->
                    when (state) {
                        is ScreenState.Success -> adapter.submitContacts(state.data)
                        is ScreenState.Error -> state.cachedData?.let(adapter::submitContacts)
                        else -> Unit
                    }
                } }
                launch { viewModel.createdChat.collect { state ->
                    when (state) {
                        is ScreenState.Success -> findNavController().navigate(
                            R.id.action_newMessageFragment_to_conversationFragment,
                            Bundle().apply {
                                putLong("chatId", state.data.id)
                                putString("chatTitle", state.data.title)
                            },
                            navOptions {
                                popUpTo(R.id.chatFragment) { inclusive = false }
                            }
                        )
                        is ScreenState.Error -> android.widget.Toast.makeText(requireContext(), state.message, android.widget.Toast.LENGTH_LONG).show()
                        else -> Unit
                    }
                } }
            }
        }
        viewModel.loadNewMessageContacts()
    }

    override fun onDestroyView() { searchJob?.cancel(); super.onDestroyView(); _binding = null }
}
