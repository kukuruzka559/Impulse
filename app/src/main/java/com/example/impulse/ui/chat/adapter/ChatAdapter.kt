package com.example.impulse.ui.chat.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.domain.model.Chat
import com.example.impulse.databinding.ItemChatBinding
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.R

class ChatAdapter(
    private val chats: List<Chat>,
    private val onClick: (Chat) -> Unit
) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    inner class ChatViewHolder(
        val binding: ItemChatBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ChatViewHolder {
        val binding = ItemChatBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return ChatViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ChatViewHolder,
        position: Int
    ) {
        val chat = chats[position]

        with(holder.binding) {
            chatTitle.text = chat.title
            chatLastMessage.text = chat.lastMessage
            chatDate.text = chat.date
            chatAvatar.loadImpulseImage(
                chat.avatarUrl,
                if (chat.type == "GROUP") R.drawable.ic_users else R.drawable.ic_avatar_placeholder,
                circleCrop = chat.type != "GROUP"
            )

            root.setOnClickListener {
                onClick(chat)
            }
        }
    }

    override fun getItemCount() = chats.size
}
