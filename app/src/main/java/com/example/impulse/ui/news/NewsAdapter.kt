
package com.example.impulse.ui.news

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import com.example.impulse.R
import com.example.impulse.domain.model.News
import com.example.impulse.databinding.ItemNewsBinding
import com.example.impulse.ui.images.loadImpulseImage

class NewsAdapter(
    newsList: List<News>,
    private val showEditButton: Boolean = false,
    private val onLike: (News) -> Unit = {},
    private val onComments: (News) -> Unit = {},
    private val onAuthorClick: (Long) -> Unit = {},
    private val onEdit: (News) -> Unit = {},
    private val onNewsClick: (News) -> Unit = {},
    private val onShare: ((News) -> Unit)? = null
) : RecyclerView.Adapter<NewsAdapter.NewsViewHolder>() {

    private var newsList: List<News> = newsList.toList()

    fun submitList(items: List<News>) {
        val updatedItems = items.toList()
        val previousItems = newsList
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = previousItems.size
            override fun getNewListSize(): Int = updatedItems.size

            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                previousItems[oldItemPosition].id == updatedItems[newItemPosition].id

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                previousItems[oldItemPosition] == updatedItems[newItemPosition]
        })
        newsList = updatedItems
        diff.dispatchUpdatesTo(this)
    }

    class NewsViewHolder(
        val binding: ItemNewsBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): NewsViewHolder {
        val binding = ItemNewsBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return NewsViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: NewsViewHolder,
        position: Int
    ) {
        val news = newsList[position]
        holder.itemView.setOnClickListener { onNewsClick(news) }

        holder.binding.apply {
            tvNewsTitle.text = news.title
            tvNewsDescription.text = news.description
            tvNewsAuthor.text = news.author
            tvNewsLikes.text = news.likes.toString()
            tvNewsComments.text = root.context.getString(R.string.news_comments_count, news.commentsCount)
            ivNewsImage.loadImpulseImage(news.imageUrl, R.drawable.news_placeholder)
            ivNewsAuthorAvatar.loadImpulseImage(news.authorAvatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
            newsLikeAction.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(
                    root.context,
                    if (news.isLiked) R.color.color_accent_blue else R.color.color_white
                )
            )
            ivNewsLike.setImageResource(if (news.isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart)
            ivNewsLike.imageTintList = ColorStateList.valueOf(
                if (news.isLiked) ContextCompat.getColor(root.context, R.color.color_white)
                else ContextCompat.getColor(root.context, R.color.color_dark_gray)
            )
            tvNewsLikes.setTextColor(
                if (news.isLiked) ContextCompat.getColor(root.context, R.color.color_white)
                else ContextCompat.getColor(root.context, R.color.color_dark_gray)
            )
            tvNewsLikes.setOnClickListener { onLike(news) }
            ivNewsLike.setOnClickListener { onLike(news) }
            tvNewsComments.setOnClickListener { onComments(news) }
            val openAuthor = View.OnClickListener {
                if (news.authorId > 0L) onAuthorClick(news.authorId)
            }
            tvNewsAuthor.setOnClickListener(openAuthor)
            ivNewsAuthorAvatar.setOnClickListener(openAuthor)
            btnShareNews.setOnClickListener {
                onShare?.let {
                    it(news)
                    return@setOnClickListener
                }
                val shareText = listOf(news.title, news.description)
                    .filter(String::isNotBlank)
                    .joinToString("\n\n")
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TITLE, news.title)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                root.context.startActivity(
                    Intent.createChooser(shareIntent, root.context.getString(R.string.share_news))
                )
            }

            btnEditNews.visibility = if (showEditButton) {
                View.VISIBLE
            } else {
                View.GONE
            }
            btnEditNews.setOnClickListener { onEdit(news) }
        }
    }

    override fun getItemCount(): Int = newsList.size
}
