
package com.example.impulse.ui.profile

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.data.model.News
import com.example.impulse.databinding.ItemProfileNewsBinding

class ProfileNewsAdapter(
    private val newsList: List<News>,
    private val authorAvatar: Int
) : RecyclerView.Adapter<ProfileNewsAdapter.NewsViewHolder>() {

    inner class NewsViewHolder(
        val binding: ItemProfileNewsBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): NewsViewHolder {

        val binding = ItemProfileNewsBinding.inflate(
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
        val binding = holder.binding

        binding.ivNewsImage.setImageResource(news.imageRes)
        binding.tvNewsTitle.text = news.title
        binding.tvNewsDescription.text = news.description
        binding.tvNewsAuthor.text = news.author
        binding.tvNewsLikes.text = news.likes.toString()

        binding.ivNewsAuthorAvatar.setImageResource(authorAvatar)
    }

    override fun getItemCount(): Int = newsList.size
}
