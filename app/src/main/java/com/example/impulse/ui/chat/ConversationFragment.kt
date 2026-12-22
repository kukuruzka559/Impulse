package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.ImageView
import android.view.LayoutInflater
import androidx.core.view.setPadding
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.databinding.FragmentConversationBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.ui.news.NewsDetailFragment
import kotlinx.coroutines.launch

class ConversationFragment : Fragment(R.layout.fragment_conversation) {
    private var _binding: FragmentConversationBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ConversationViewModel by viewModels()
    private val chatId get() = arguments?.getLong("chatId", -1L) ?: -1L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentConversationBinding.bind(view)
        binding.conversationTitle.text = arguments?.getString("chatTitle") ?: "Сообщения"
        binding.backButton.setOnClickListener { findNavController().popBackStack() }
        binding.sendButton.setOnClickListener {
            val text = binding.messageInput.text?.toString().orEmpty().trim()
            if (text.isNotEmpty()) {
                viewModel.send(text)
                binding.messageInput.setText("")
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.messages.collect { state ->
                    when (state) {
                        is ScreenState.Success -> renderMessages(state.data)
                        is ScreenState.Error -> {
                            state.cachedData?.let(::renderMessages)
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                        ScreenState.Empty -> binding.messageList.removeAllViews()
                        else -> Unit
                    }
                } }
                launch { viewModel.sendState.collect { state ->
                    if (state is ScreenState.Error) Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                } }
            }
        }
        if (chatId > 0) viewModel.loadChat(chatId)
    }

    private fun renderMessages(messages: List<com.example.impulse.domain.model.Message>) {
        val container = binding.messageList
        container.removeAllViews()
        val currentUserId = viewModel.currentUserId
        messages.forEach { message ->
            val mine = message.senderId == currentUserId
            val row = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (8 * resources.displayMetrics.density).toInt()
                }
                gravity = if (mine) Gravity.END else Gravity.START
            }
            val sharedNews = SharedNewsMessage.decode(message.content)
            if (sharedNews != null) {
                val card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_shared_news_message, container, false)
                card.layoutParams = LinearLayout.LayoutParams(
                    (resources.displayMetrics.widthPixels * 0.78f).toInt(),
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                card.findViewById<TextView>(R.id.sharedNewsTitle).text = sharedNews.title
                card.findViewById<TextView>(R.id.sharedNewsDescription).text = sharedNews.description
                card.findViewById<ImageView>(R.id.sharedNewsImage).apply {
                    if (sharedNews.imageUrl.isNullOrBlank()) {
                        visibility = View.GONE
                    } else {
                        visibility = View.VISIBLE
                        loadImpulseImage(sharedNews.imageUrl, R.drawable.news_placeholder)
                    }
                }
                card.setOnClickListener {
                    findNavController().navigate(
                        R.id.action_global_newsDetailFragment,
                        Bundle().apply { putLong(NewsDetailFragment.ARG_NEWS_ID, sharedNews.newsId) }
                    )
                }
                row.addView(card)
                container.addView(row)
                return@forEach
            }
            val bubble = TextView(requireContext()).apply {
                text = message.content.ifBlank { message.attachmentUrl.orEmpty() }
                setPadding((14 * resources.displayMetrics.density).toInt())
                setTextColor(if (mine) resources.getColor(R.color.color_white, null) else resources.getColor(R.color.text_secondary, null))
                background = ResourcesCompat.getDrawable(
                    resources,
                    if (mine) R.drawable.bg_message_sent else R.drawable.bg_message_received,
                    null
                )
                maxWidth = (resources.displayMetrics.widthPixels * 0.75f).toInt()
            }
            row.addView(bubble)
            container.addView(row)
        }
        binding.messageScroll.post { binding.messageScroll.fullScroll(View.FOCUS_DOWN) }
    }

    override fun onResume() { super.onResume(); if (chatId > 0) viewModel.refresh() }
    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
