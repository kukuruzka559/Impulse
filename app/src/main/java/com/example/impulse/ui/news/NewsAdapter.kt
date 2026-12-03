
package com.example.impulse.ui.news

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.data.model.News
import com.example.impulse.databinding.ItemNewsBinding

class NewsAdapter(
    private val newsList: List<News>,
    private val showEditButton: Boolean = false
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

            ivNewsImage.setImageResource(news.imageRes)

            btnEditNews.visibility = if (showEditButton) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
    }

    override fun getItemCount(): Int = newsList.size
}
