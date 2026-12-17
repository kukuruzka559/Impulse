
package com.example.impulse.ui.news

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.example.impulse.R
import com.example.impulse.domain.model.News
import com.example.impulse.databinding.ItemNewsBinding

class NewsAdapter(
    private val newsList: List<News>,
    private val showEditButton: Boolean = false,
    private val onLike: (News) -> Unit = {},
    private val onComments: (News) -> Unit = {}
) : RecyclerView.Adapter<NewsAdapter.NewsViewHolder>() {

    inner class NewsViewHolder(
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

        holder.binding.apply {
            tvNewsTitle.text = news.title
            tvNewsDescription.text = news.description
            tvNewsAuthor.text = news.author
            tvNewsLikes.text = news.likes.toString()
            tvNewsComments.text = "${news.commentsCount} комментариев"
            Glide.with(ivNewsImage).load(news.imageUrl)
                .placeholder(R.drawable.news_placeholder)
                .error(R.drawable.news_placeholder)
                .into(ivNewsImage)
            Glide.with(ivNewsAuthorAvatar).load(news.authorAvatarUrl)
                .placeholder(R.drawable.ic_avatar_placeholder)
                .error(R.drawable.ic_avatar_placeholder)
                .into(ivNewsAuthorAvatar)
            ivNewsLike.imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(root.context, if (news.isLiked) R.color.color_accent_blue else R.color.color_gray)
            )
            tvNewsLikes.setOnClickListener { onLike(news) }
            ivNewsLike.setOnClickListener { onLike(news) }
            tvNewsComments.setOnClickListener { onComments(news) }

            btnEditNews.visibility = if (showEditButton) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
    }

    override fun getItemCount(): Int = newsList.size
}
