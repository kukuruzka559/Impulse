package com.example.impulse.ui.profile

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.databinding.ItemProfileUserBinding
import com.example.impulse.domain.model.User
import com.example.impulse.ui.images.loadImpulseImage

class ProfileUserListAdapter(
    private val showUnfollow: Boolean,
    private val onUserClick: (Long) -> Unit,
    private val onUnfollow: (User) -> Unit
) : RecyclerView.Adapter<ProfileUserListAdapter.UserViewHolder>() {
    private val users = mutableListOf<User>()
    private val pending = mutableSetOf<Long>()

    fun submit(items: List<User>) { users.clear(); users.addAll(items); notifyDataSetChanged() }
    fun remove(id: Long) { val index = users.indexOfFirst { it.id == id }; if (index >= 0) { users.removeAt(index); notifyItemRemoved(index) } }
    fun setPending(id: Long, value: Boolean) { if (value) pending.add(id) else pending.remove(id); val index = users.indexOfFirst { it.id == id }; if (index >= 0) notifyItemChanged(index) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = UserViewHolder(
        ItemProfileUserBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )
    override fun getItemCount() = users.size
    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = users[position]
        with(holder.binding) {
            tvName.text = user.fullName
            ivAvatar.loadImpulseImage(user.avatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
            btnUnfollow.visibility = if (showUnfollow) View.VISIBLE else View.GONE
            btnUnfollow.isEnabled = user.id !in pending
            btnUnfollow.setOnClickListener { onUnfollow(user) }
            root.setOnClickListener { onUserClick(user.id) }
        }
    }
    class UserViewHolder(val binding: ItemProfileUserBinding) : RecyclerView.ViewHolder(binding.root)
}
