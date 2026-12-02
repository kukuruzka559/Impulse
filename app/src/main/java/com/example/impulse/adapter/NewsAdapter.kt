package com.example.impulse.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.data.model.News
import com.example.impulse.databinding.ItemNewsBinding

class NewsAdapter(
    private val news: List<News>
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
        val item = news[position]

        with(holder.binding) {
            newsTitle.text = item.title
            newsDescription.text = item.description
            newsAuthor.text = item.author
            newsLikes.text = "♡ ${item.likes}"
            newsImage.setImageResource(item.imageRes)
        }
    }

    override fun getItemCount() = news.size
}
