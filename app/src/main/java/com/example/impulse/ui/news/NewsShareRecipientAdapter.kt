package com.example.impulse.ui.news

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.ui.images.loadImpulseImage

data class NewsShareRecipient(
    val key: String,
    val title: String,
    val initials: String,
    val avatarUrl: String? = null,
    val chatId: Long? = null,
    val userId: Long? = null
)

class NewsShareRecipientAdapter(
    private val onClick: (NewsShareRecipient) -> Unit
) : RecyclerView.Adapter<NewsShareRecipientAdapter.RecipientViewHolder>() {
    private var recipients: List<NewsShareRecipient> = emptyList()
    private var selectedKeys: Set<String> = emptySet()

    fun submit(items: List<NewsShareRecipient>, selected: Set<String>) {
        val oldRecipients = recipients
        val oldSelected = selectedKeys
        recipients = items.toList()
        selectedKeys = selected.toSet()
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldRecipients.size
            override fun getNewListSize(): Int = recipients.size

            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                oldRecipients[oldItemPosition].key == recipients[newItemPosition].key

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                val oldItem = oldRecipients[oldItemPosition]
                val newItem = recipients[newItemPosition]
                return oldItem == newItem && (oldItem.key in oldSelected) == (newItem.key in selectedKeys)
            }
        })
        diff.dispatchUpdatesTo(this)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecipientViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_news_share_recipient, parent, false)
        return RecipientViewHolder(view)
    }

    override fun onBindViewHolder(holder: RecipientViewHolder, position: Int) {
        val item = recipients[position]
        val selected = item.key in selectedKeys
        holder.title.text = item.title
        holder.check.visibility = if (selected) View.VISIBLE else View.GONE
        holder.avatar.setImageDrawable(null)
        if (item.avatarUrl.isNullOrBlank()) {
            holder.avatar.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (selected) Color.rgb(71, 146, 255) else Color.rgb(229, 240, 255))
            }
            holder.initials.visibility = View.VISIBLE
            holder.initials.text = item.initials.ifBlank { item.title.take(1).uppercase() }
            holder.initials.setTextColor(if (selected) Color.WHITE else Color.rgb(70, 75, 82))
        } else {
            holder.initials.visibility = View.GONE
            holder.avatar.loadImpulseImage(item.avatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
        }
        holder.itemView.isSelected = selected
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = recipients.size

    class RecipientViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val avatar: ImageView = view.findViewById(R.id.recipientAvatar)
        val initials: TextView = view.findViewById(R.id.recipientInitials)
        val title: TextView = view.findViewById(R.id.recipientTitle)
        val check: ImageView = view.findViewById(R.id.recipientCheck)
    }
}
