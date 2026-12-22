package com.example.impulse.ui.news

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.databinding.FragmentNewsDetailBinding
import com.example.impulse.domain.model.Comment
import com.example.impulse.domain.model.News
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.chat.ChatViewModel
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.ui.profile.ProfileFragment
import kotlinx.coroutines.launch

class NewsDetailFragment : Fragment(R.layout.fragment_news_detail) {
    private var _binding: FragmentNewsDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NewsViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()
    private var displayedNews: News? = null

    private val newsId: Long
        get() = arguments?.getLong(ARG_NEWS_ID, -1L) ?: -1L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNewsDetailBinding.bind(view)
        binding.btnDetailBack.setOnClickListener { findNavController().navigateUp() }
        binding.likeAction.setOnClickListener { viewModel.toggleLike(newsId) }
        binding.btnAddComment.setOnClickListener { sendComment() }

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
                launch { viewModel.observeComments(newsId).collect(::renderComments) }
                launch {
                    viewModel.commentError.collect { error ->
                        if (error != null) Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        viewModel.refreshDetail(newsId)
    }

    private fun bindNews(news: News) {
        val previous = displayedNews
        if (previous != null && previous.copy(likes = news.likes, isLiked = news.isLiked) == news) {
            bindLikeAction(news)
            displayedNews = news
            return
        }

        binding.ivDetailNewsImage.loadImpulseImage(news.imageUrl, R.drawable.news_placeholder)
        binding.tvDetailNewsTitle.text = news.title
        binding.tvDetailNewsDescription.text = news.description
        binding.tvDetailAuthor.text = news.author
        binding.ivDetailAuthorAvatar.loadImpulseImage(
            news.authorAvatarUrl,
            R.drawable.ic_avatar_placeholder,
            circleCrop = true
        )
        bindLikeAction(news)

        val openAuthor = View.OnClickListener {
            if (news.authorId > 0L) {
                findNavController().navigate(
                    R.id.profileFragment,
                    Bundle().apply { putLong(ProfileFragment.ARG_PROFILE_USER_ID, news.authorId) }
                )
            }
        }
        binding.tvDetailAuthor.setOnClickListener(openAuthor)
        binding.ivDetailAuthorAvatar.setOnClickListener(openAuthor)
        binding.btnShareNews.setOnClickListener {
            NewsShareSheet(this, chatViewModel, binding.root).show(news)
        }

        binding.articleContainer.visibility = View.VISIBLE
        binding.detailStatus.visibility = View.GONE
        binding.commentsHeader.visibility = View.VISIBLE
        binding.commentsContainer.visibility = View.VISIBLE
        binding.commentComposer.visibility = View.VISIBLE
        displayedNews = news
    }

    private fun bindLikeAction(news: News) {
        val context = requireContext()
        binding.tvDetailLikes.text = news.likes.toString()
        binding.likeAction.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                context,
                if (news.isLiked) R.color.color_accent_blue else R.color.color_white
            )
        )
        binding.ivDetailLike.setImageResource(
            if (news.isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart
        )
        binding.ivDetailLike.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                context,
                if (news.isLiked) R.color.color_white else R.color.color_dark_gray
            )
        )
        binding.tvDetailLikes.setTextColor(
            ContextCompat.getColor(
                context,
                if (news.isLiked) R.color.color_white else R.color.color_dark_gray
            )
        )
    }

    private fun renderComments(comments: List<Comment>) {
        if (_binding == null) return
        binding.tvDetailCommentsCount.text = comments.size.toString()
        binding.commentsContainer.removeAllViews()
        if (comments.isEmpty()) {
            binding.commentsContainer.addView(TextView(requireContext()).apply {
                text = "Комментариев пока нет"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                setPadding(0, dp(12), 0, dp(12))
            })
            return
        }

        comments.forEach { comment ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.TOP
                setPadding(0, dp(5), 0, dp(5))
            }
            val avatar = ImageView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                    marginEnd = dp(8)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                loadImpulseImage(comment.authorAvatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
            }
            val textColumn = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                background = ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_comment)
                setPadding(dp(10), dp(8), dp(10), dp(8))
            }
            textColumn.addView(TextView(requireContext()).apply {
                text = comment.authorName.ifBlank { "Пользователь" }
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_charcoal))
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            textColumn.addView(TextView(requireContext()).apply {
                text = comment.content
                setTextColor(ContextCompat.getColor(requireContext(), R.color.color_dark_gray))
                textSize = 13f
                setPadding(0, dp(3), 0, 0)
            })
            val openCommentAuthor = View.OnClickListener {
                if (comment.authorId > 0L) {
                    findNavController().navigate(
                        R.id.profileFragment,
                        Bundle().apply {
                            putLong(ProfileFragment.ARG_PROFILE_USER_ID, comment.authorId)
                        }
                    )
                }
            }
            avatar.setOnClickListener(openCommentAuthor)
            textColumn.setOnClickListener(openCommentAuthor)
            row.addView(avatar)
            row.addView(textColumn)
            binding.commentsContainer.addView(row)
        }
    }

    private fun sendComment() {
        val content = binding.etNewComment.text?.toString()?.trim().orEmpty()
        if (content.isBlank()) {
            binding.etNewComment.error = "Введите комментарий"
            return
        }
        binding.btnAddComment.isEnabled = false
        viewModel.addComment(newsId, content) { success ->
            if (_binding != null) {
                binding.btnAddComment.isEnabled = true
                if (success) binding.etNewComment.setText("")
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
        displayedNews = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val ARG_NEWS_ID = "newsId"
    }
}
