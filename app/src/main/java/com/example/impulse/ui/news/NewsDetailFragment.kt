package com.example.impulse.ui.news

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.databinding.FragmentNewsDetailBinding
import com.example.impulse.databinding.ItemNewsBinding
import com.example.impulse.domain.model.Comment
import com.example.impulse.domain.model.News
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.ui.profile.ProfileFragment
import kotlinx.coroutines.launch

class NewsDetailFragment : Fragment(R.layout.fragment_news_detail) {
    private var _binding: FragmentNewsDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NewsViewModel by viewModels()
    private var postBinding: ItemNewsBinding? = null

    private val newsId: Long
        get() = arguments?.getLong(ARG_NEWS_ID, -1L) ?: -1L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNewsDetailBinding.bind(view)
        postBinding = ItemNewsBinding.inflate(layoutInflater, binding.newsCardContainer, true)
        postBinding?.btnEditNews?.visibility = View.GONE
        postBinding?.tvNewsComments?.setOnClickListener {
            binding.scrollDetail.post {
                binding.scrollDetail.smoothScrollTo(0, binding.tvDetailCommentsTitle.top)
            }
        }
        postBinding?.ivNewsLike?.setOnClickListener { viewModel.toggleLike(newsId) }
        postBinding?.tvNewsLikes?.setOnClickListener { viewModel.toggleLike(newsId) }

        binding.btnAddComment.setOnClickListener {
            val content = binding.etNewComment.text?.toString()?.trim().orEmpty()
            if (content.isBlank()) {
                binding.etNewComment.error = "Введите комментарий"
                return@setOnClickListener
            }
            binding.btnAddComment.isEnabled = false
            viewModel.addComment(newsId, content) { success ->
                if (_binding != null) {
                    binding.btnAddComment.isEnabled = true
                    if (success) binding.etNewComment.setText("")
                }
            }
        }

        if (newsId <= 0L) {
            showStatus("Не удалось определить новость")
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.news.collect { state ->
                        val news = when (state) {
                            is ScreenState.Success -> state.data.firstOrNull { it.id == newsId }
                            is ScreenState.Error -> state.cachedData?.firstOrNull { it.id == newsId }
                            else -> null
                        }
                        if (news != null) bindNews(news)
                        else if (state is ScreenState.Error) showStatus(state.message)
                        else if (state is ScreenState.Empty) showStatus("Новость не найдена")
                    }
                }
                launch {
                    viewModel.observeComments(newsId).collect(::renderComments)
                }
                launch {
                    viewModel.commentError.collect { error ->
                        if (error != null) Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        viewModel.refreshComments(newsId)
        viewModel.refresh()
    }

    private fun bindNews(news: News) {
        val card = postBinding ?: return
        card.tvNewsTitle.text = news.title
        card.tvNewsDescription.text = news.description
        card.tvNewsAuthor.text = news.author
        card.tvNewsLikes.text = news.likes.toString()
        card.tvNewsComments.text = "${news.commentsCount} комментариев"
        card.ivNewsImage.loadImpulseImage(news.imageUrl, R.drawable.news_placeholder)
        card.ivNewsAuthorAvatar.loadImpulseImage(
            news.authorAvatarUrl,
            R.drawable.ic_avatar_placeholder,
            circleCrop = true
        )
        card.ivNewsLike.imageTintList = android.content.res.ColorStateList.valueOf(
            ContextCompat.getColor(
                requireContext(),
                if (news.isLiked) R.color.color_accent_blue else R.color.color_gray
            )
        )
        val openAuthor = View.OnClickListener {
            if (news.authorId > 0L) {
                findNavController().navigate(
                    R.id.profileFragment,
                    Bundle().apply { putLong(ProfileFragment.ARG_PROFILE_USER_ID, news.authorId) }
                )
            }
        }
        card.tvNewsAuthor.setOnClickListener(openAuthor)
        card.ivNewsAuthorAvatar.setOnClickListener(openAuthor)
        binding.newsCardContainer.visibility = View.VISIBLE
        binding.detailStatus.visibility = View.GONE
        binding.tvDetailCommentsTitle.visibility = View.VISIBLE
        binding.commentsContainer.visibility = View.VISIBLE
        binding.commentComposer.visibility = View.VISIBLE
    }

    private fun renderComments(comments: List<Comment>) {
        if (_binding == null) return
        binding.tvDetailCommentsTitle.text = "Комментарии (${comments.size})"
        postBinding?.tvNewsComments?.text = "${comments.size} комментариев"
        binding.commentsContainer.removeAllViews()
        if (comments.isEmpty()) {
            binding.commentsContainer.addView(TextView(requireContext()).apply {
                text = "Комментариев пока нет"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                setPadding(dp(4), dp(12), dp(4), dp(12))
            })
            return
        }
        comments.forEachIndexed { index, comment ->
            val item = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(4), dp(12), dp(4), dp(12))
            }
            item.addView(TextView(requireContext()).apply {
                text = comment.authorName.ifBlank { "Пользователь" }
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_accent_blue))
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            item.addView(TextView(requireContext()).apply {
                text = comment.content
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_dark_gray))
                textSize = 16f
                setPadding(0, dp(4), 0, 0)
            })
            binding.commentsContainer.addView(item)
            if (index < comments.lastIndex) {
                binding.commentsContainer.addView(View(requireContext()).apply {
                    setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.color_background_light_gray))
                    layoutParams = LinearLayout.LayoutParams(-1, dp(1))
                })
            }
        }
    }

    private fun showStatus(message: String) {
        if (_binding == null) return
        binding.detailStatus.text = message
        binding.detailStatus.visibility = View.VISIBLE
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        postBinding = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val ARG_NEWS_ID = "newsId"
    }
}
