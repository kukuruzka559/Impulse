package com.example.impulse.ui.chat


import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse

.R
import com.example.impulse

.adapter.ChatAdapter
import com.example.impulse

.data.model.Chat
import com.example.impulse

.databinding.FragmentChatBinding

class ChatFragment : Fragment(R.layout.fragment_chat) {

    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!

    private val groups = listOf(
        Chat(
            "Название",
            "Ежедневная порция Слова: как небольшой стих из Притч может...",
            "ПН"
        ),
        Chat(
            "Волонтёры Минска",
            "Обсуждение предстоящих мероприятий",
            "ВТ"
        )
    )

    private val personalChats = listOf(
        Chat(
            "Антон Горкин",
            "Привет! Увидимся на мероприятии?",
            "СР"
        ),
        Chat(
            "Мария Иванова",
            "Спасибо за помощь!",
            "ЧТ"
        )
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentChatBinding.bind(view)

        binding.chatsRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.chatsRecyclerView.adapter =
            ChatAdapter(groups)

        binding.chatTabs.addOnTabSelectedListener(
            object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {

                override fun onTabSelected(
                    tab: com.google.android.material.tabs.TabLayout.Tab
                ) {
                    val chats = if (tab.position == 0) {
                        groups
                    } else {
                        personalChats
                    }

                    binding.chatsRecyclerView.adapter =
                        ChatAdapter(chats)
                }

                override fun onTabUnselected(
                    tab: com.google.android.material.tabs.TabLayout.Tab
                ) {}

                override fun onTabReselected(
                    tab: com.google.android.material.tabs.TabLayout.Tab
                ) {}
            }
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

