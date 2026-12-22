package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.ui.chat.adapter.ChatAdapter
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.Message
import com.example.impulse.databinding.FragmentChatBinding
import com.example.impulse.ui.chat.adapter.ContactAdapter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.launch

class ChatFragment : Fragment(R.layout.fragment_chat) {

    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChatViewModel by viewModels()
    private var searchQuery = ""
    private var currentChats: List<Chat> = emptyList()
    private var matchingMessages: List<Message> = emptyList()
    private var contactSearchJob: Job? = null
    private lateinit var contactsAdapter: ContactAdapter

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentChatBinding.bind(view)

        binding.chatsRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())
        binding.searchContactsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        contactsAdapter = ContactAdapter(emptyList()) { contact, _ ->
            viewModel.createPrivateChat(contact.id)
        }
        binding.searchContactsRecyclerView.adapter = contactsAdapter

        binding.chatsRecyclerView.adapter = ChatAdapter(emptyList()) { chat ->
            findNavController().navigate(R.id.action_chatFragment_to_conversationFragment, Bundle().apply {
                putLong("chatId", chat.id)
                putString("chatTitle", chat.title)
            })
        }
        binding.chatMode.addOnButtonCheckedListener { _, _, isChecked ->
            if (isChecked) {
                val state = viewModel.chats.value
                val items = when (state) {
                    is com.example.impulse.ui.ScreenState.Success -> state.data
                    is com.example.impulse.ui.ScreenState.Error -> state.cachedData.orEmpty()
                    else -> emptyList()
                }
                renderChats(items)
            }
        }

        binding.newChatButton.setOnClickListener {
            findNavController().navigate(
                R.id.action_chatFragment_to_newMessageFragment
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.chats.collect { state ->
                        val items = when (state) {
                            is com.example.impulse.ui.ScreenState.Success -> state.data
                            is com.example.impulse.ui.ScreenState.Error -> state.cachedData.orEmpty()
                            else -> emptyList()
                        }
                        currentChats = items
                        renderChats(items)
                    }
                }
                launch {
                    viewModel.contacts.collect { state ->
                        val contacts = when (state) {
                            is com.example.impulse.ui.ScreenState.Success -> state.data
                            is com.example.impulse.ui.ScreenState.Error -> state.cachedData.orEmpty()
                            else -> emptyList()
                        }
                        contactsAdapter.submitContacts(contacts.filter { it.name.contains(searchQuery.trim(), true) })
                        updateSearchVisibility(contacts.filter { it.name.contains(searchQuery.trim(), true) }.isNotEmpty())
                    }
                }
                launch {
                    viewModel.matchingMessages.collect { messages ->
                        matchingMessages = messages
                        renderChats(currentChats)
                    }
                }
                launch {
                    viewModel.createdChat.collect { state ->
                        if (state is com.example.impulse.ui.ScreenState.Success && findNavController().currentDestination?.id == R.id.chatFragment) {
                            findNavController().navigate(R.id.action_chatFragment_to_conversationFragment, Bundle().apply {
                                putLong("chatId", state.data.id)
                                putString("chatTitle", state.data.title)
                            })
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshChats()
    }

    private fun renderChats(items: List<Chat> = emptyList()) {
        if (_binding == null) return
        val type = if (binding.chatMode.checkedButtonId == R.id.chatGroups) "GROUP" else "PRIVATE"
        val query = searchQuery.trim()
        val messageByChat = matchingMessages.filter { it.content.contains(query, true) }.groupBy { it.chatId }
        val visibleChats = items.filter { chat ->
            chat.type == type && (query.isBlank() || chat.title.contains(query, true) ||
                chat.lastMessage.contains(query, true) || chat.id in messageByChat)
        }.map { chat ->
            messageByChat[chat.id]?.firstOrNull()?.let { chat.copy(lastMessage = it.content) } ?: chat
        }
        binding.searchChatsLabel.visibility = if (query.isNotBlank()) View.VISIBLE else View.GONE
        binding.chatsRecyclerView.adapter = ChatAdapter(visibleChats) { chat ->
                findNavController().navigate(R.id.action_chatFragment_to_conversationFragment, Bundle().apply {
                    putLong("chatId", chat.id)
                    putString("chatTitle", chat.title)
                })
            }
    }

    fun onSearchQueryChanged(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        if (_binding == null) return
        contactSearchJob?.cancel()
        if (query.isBlank()) {
            binding.searchContactsRecyclerView.visibility = View.GONE
            binding.searchContactsLabel.visibility = View.GONE
            contactsAdapter.submitContacts(emptyList())
        } else {
            contactSearchJob = viewLifecycleOwner.lifecycleScope.launch {
                delay(250.milliseconds)
                viewModel.searchContacts(query.trim())
            }
        }
        viewModel.searchMessages(query)
        renderChats(currentChats)
    }

    val currentSearchQuery: String get() = searchQuery

    private fun updateSearchVisibility(hasContacts: Boolean) {
        if (_binding == null) return
        val showContacts = searchQuery.isNotBlank() && hasContacts
        binding.searchContactsRecyclerView.visibility = if (showContacts) View.VISIBLE else View.GONE
        binding.searchContactsLabel.visibility = if (showContacts) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        contactSearchJob?.cancel()
        super.onDestroyView()
        _binding = null
    }
}
