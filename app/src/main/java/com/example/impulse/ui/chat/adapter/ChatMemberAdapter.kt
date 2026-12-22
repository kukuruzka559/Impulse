package com.example.impulse.ui.chat.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.databinding.ItemChatMemberBinding
import com.example.impulse.domain.model.User
import com.example.impulse.ui.images.loadImpulseImage

class ChatMemberAdapter(
    private val members: List<User>,
    private val creatorId: Long?,
    private val managementMode: Boolean,
    private val onClick: (User) -> Unit,
    private val onRemove: (User) -> Unit
) : RecyclerView.Adapter<ChatMemberAdapter.MemberViewHolder>() {

    class MemberViewHolder(val binding: ItemChatMemberBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MemberViewHolder = MemberViewHolder(
        ItemChatMemberBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: MemberViewHolder, position: Int) {
        val user = members[position]
        holder.binding.memberName.text = user.fullName.trim().ifBlank {
            holder.itemView.context.getString(R.string.chat_member_fallback, user.id)
        }
        holder.binding.memberAvatar.loadImpulseImage(
            user.avatarUrl,
            R.drawable.ic_avatar_placeholder,
            circleCrop = true
        )
        val isCreator = user.id == creatorId
        holder.binding.memberCreatorBadge.visibility = if (isCreator) android.view.View.VISIBLE else android.view.View.GONE
        holder.binding.memberRemoveButton.visibility =
            if (managementMode && !isCreator) android.view.View.VISIBLE else android.view.View.GONE
        holder.binding.memberOpenChevron.visibility =
            if (managementMode) android.view.View.GONE else android.view.View.VISIBLE
        holder.binding.memberRemoveButton.setOnClickListener { onRemove(user) }
        holder.itemView.setOnClickListener { onClick(user) }
    }

    override fun getItemCount(): Int = members.size
}
