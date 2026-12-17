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
import com.example.impulse.databinding.FragmentChatBinding
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class ChatFragment : Fragment(R.layout.fragment_chat) {

    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChatViewModel by viewModels()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentChatBinding.bind(view)

        binding.chatsRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.chatsRecyclerView.adapter = ChatAdapter(emptyList()) { chat ->
            findNavController().navigate(R.id.action_chatFragment_to_conversationFragment, Bundle().apply {
                putLong("chatId", chat.id)
                putString("chatTitle", chat.title)
            })
        }
        binding.chatTabs.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {

                override fun onTabSelected(tab: TabLayout.Tab) {
                    val state = viewModel.chats.value
                    val items = when (state) {
                        is com.example.impulse.ui.ScreenState.Success -> state.data
                        is com.example.impulse.ui.ScreenState.Error -> state.cachedData.orEmpty()
                        else -> emptyList()
                    }
                    renderChats(items)
                }

                override fun onTabUnselected(tab: TabLayout.Tab) {}

                override fun onTabReselected(tab: TabLayout.Tab) {}
            }
        )

        binding.newChatButton.setOnClickListener {
            findNavController().navigate(
                R.id.action_chatFragment_to_newMessageFragment
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.chats.collect { state ->
                    val items = when (state) {
                        is com.example.impulse.ui.ScreenState.Success -> state.data
                        is com.example.impulse.ui.ScreenState.Error -> state.cachedData.orEmpty()
                        else -> emptyList()
                    }
                    renderChats(items)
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
        val type = if (binding.chatTabs.selectedTabPosition == 0) "GROUP" else "PRIVATE"
        binding.chatsRecyclerView.adapter = ChatAdapter(items.filter { it.type == type }) { chat ->
                findNavController().navigate(R.id.action_chatFragment_to_conversationFragment, Bundle().apply {
                    putLong("chatId", chat.id)
                    putString("chatTitle", chat.title)
                })
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
