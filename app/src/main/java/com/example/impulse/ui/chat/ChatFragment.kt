package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.ui.chat.adapter.ChatAdapter
import com.example.impulse.data.model.Chat
import com.example.impulse.databinding.FragmentChatBinding
import com.google.android.material.tabs.TabLayout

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

        binding.chatTabs.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {

                override fun onTabSelected(tab: TabLayout.Tab) {
                    showChats(
                        if (tab.position == 0) {
                            viewModel.getGroups()
                        } else {
                            viewModel.getPersonalChats()
                        }
                    )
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

        refreshChats()
    }

    override fun onResume() {
        super.onResume()
        refreshChats()
    }

    private fun refreshChats() {
        if (_binding == null) return

        val chats = if (binding.chatTabs.selectedTabPosition == 0) {
            viewModel.getGroups()
        } else {
            viewModel.getPersonalChats()
        }

        showChats(chats)
    }

    private fun showChats(chats: List<Chat>) {
        binding.chatsRecyclerView.adapter =
            ChatAdapter(chats) { chat ->

                val bundle = Bundle().apply {
                    putString("chatTitle", chat.title)
                }

                findNavController().navigate(
                    R.id.action_chatFragment_to_conversationFragment,
                    bundle
                )
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
