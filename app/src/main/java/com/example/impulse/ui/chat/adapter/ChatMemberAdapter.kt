package com.example.impulse.ui.chat.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.domain.model.User
import com.example.impulse.ui.images.loadImpulseImage

class ChatMemberAdapter(
    private val members: List<User>,
    private val creatorId: Long?,
    private val managementMode: Boolean,
    private val onClick: (User) -> Unit,
    private val onRemove: (User) -> Unit
) : RecyclerView.Adapter<ChatMemberAdapter.MemberViewHolder>() {

    class MemberViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val name: TextView = itemView.findViewById(R.id.memberName)
        val avatar: ImageView = itemView.findViewById(R.id.memberAvatar)
        val creatorBadge: TextView = itemView.findViewById(R.id.memberCreatorBadge)
        val removeButton: TextView = itemView.findViewById(R.id.memberRemoveButton)
        val openChevron: ImageView = itemView.findViewById(R.id.memberOpenChevron)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MemberViewHolder = MemberViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_chat_member, parent, false)
    )

    override fun onBindViewHolder(holder: MemberViewHolder, position: Int) {
        val user = members[position]
        holder.name.text = user.fullName.trim().ifBlank {
            holder.itemView.context.getString(R.string.chat_member_fallback, user.id)
        }
        holder.avatar.loadImpulseImage(
            user.avatarUrl,
            R.drawable.ic_avatar_placeholder,
            circleCrop = true
        )
        val isCreator = user.id == creatorId
        holder.creatorBadge.visibility = if (isCreator) View.VISIBLE else View.GONE
        holder.removeButton.visibility = if (managementMode && !isCreator) View.VISIBLE else View.GONE
        holder.openChevron.visibility = if (managementMode) View.GONE else View.VISIBLE
        holder.removeButton.setOnClickListener { onRemove(user) }
        holder.itemView.setOnClickListener { onClick(user) }
    }

    override fun getItemCount(): Int = members.size
}
