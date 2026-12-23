package com.example.impulse.ui.chat.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.domain.model.Chat
import com.example.impulse.databinding.ItemChatBinding
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.R
import com.example.impulse.ui.chat.SharedNewsMessage

class ChatAdapter(
    private val chats: List<Chat>,
    private val onClick: (Chat) -> Unit
) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    class ChatViewHolder(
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
            val sharedNews = SharedNewsMessage.decode(chat.lastMessage)
            chatLastMessage.text = sharedNews?.title?.ifBlank { sharedNews.description } ?: chat.lastMessage
            chatDate.text = chat.date
            chatDivider.visibility = if (position < chats.lastIndex) android.view.View.VISIBLE else android.view.View.GONE
            if (chat.isSelfChat) {
                chatAvatar.scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
                chatAvatar.setImageResource(R.drawable.ic_star_filled)
                chatAvatar.background = androidx.core.content.ContextCompat.getDrawable(
                    chatAvatar.context,
                    R.drawable.bg_news_share_favorite
                )
                chatAvatar.contentDescription = chatTitle.context.getString(R.string.news_share_favorites)
            } else {
                chatAvatar.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                chatAvatar.background = null
                chatAvatar.setPadding(0, 0, 0, 0)
                chatAvatar.contentDescription = chatTitle.context.getString(R.string.chat_avatar_description)
                chatAvatar.loadImpulseImage(
                    chat.avatarUrl,
                    if (chat.type == "GROUP") R.drawable.ic_users else R.drawable.ic_avatar_placeholder,
                    circleCrop = true
                )
            }

            root.setOnClickListener {
                onClick(chat)
            }
        }
    }

    override fun getItemCount() = chats.size
}
