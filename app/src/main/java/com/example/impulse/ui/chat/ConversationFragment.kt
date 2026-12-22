package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.ImageView
import android.view.LayoutInflater
import android.graphics.Color
import android.text.format.DateFormat
import androidx.core.view.setPadding
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.databinding.FragmentConversationBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.ui.news.NewsDetailFragment
import com.example.impulse.ui.profile.ProfileFragment
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.example.impulse.ui.chat.adapter.ChatMemberAdapter
import kotlinx.coroutines.launch

class ConversationFragment : Fragment(R.layout.fragment_conversation) {
    private var _binding: FragmentConversationBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ConversationViewModel by viewModels()
    private val chatId get() = arguments?.getLong("chatId", -1L) ?: -1L
    val currentChat get() = viewModel.chat.value
    private var currentMessages: List<com.example.impulse.domain.model.Message> = emptyList()
    private var searchQuery = ""
    val currentSearchQuery: String get() = searchQuery
    val currentConversationTitle: String
        get() = arguments?.getString("chatTitle")?.takeIf(String::isNotBlank)
            ?: getString(R.string.chat_default_title)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentConversationBinding.bind(view)
        binding.messageInput.doAfterTextChanged { text ->
            binding.sendButton.isEnabled = !text.isNullOrBlank()
        }
        binding.sendButton.isEnabled = !binding.messageInput.text.isNullOrBlank()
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
                        is ScreenState.Success -> {
                            currentMessages = state.data
                            renderSearchResults()
                        }
                        is ScreenState.Error -> {
                            currentMessages = state.cachedData.orEmpty()
                            renderSearchResults()
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                        ScreenState.Empty -> {
                            currentMessages = emptyList()
                            renderSearchResults()
                        }
                        else -> Unit
                    }
                } }
                launch { viewModel.sendState.collect { state ->
                    if (state is ScreenState.Error) Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                } }
                launch {
                    viewModel.chat.collect { chat ->
                        (activity as? com.example.impulse.MainActivity)?.updateConversationToolbar(
                            title = chat?.title ?: currentConversationTitle,
                            subtitle = if (chat?.type == "GROUP") getString(R.string.chat_group_member_count, chat.memberIds.size) else null,
                            avatarUrl = chat?.avatarUrl,
                            isGroup = chat?.type == "GROUP"
                        )
                    }
                }
            }
        }
        if (chatId > 0) viewModel.loadChat(chatId)
    }

    fun onSearchQueryChanged(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        renderSearchResults()
    }

    fun onConversationTitleClicked() {
        viewLifecycleOwner.lifecycleScope.launch {
            val chat = viewModel.chat.value ?: viewModel.resolveChat(chatId)
            if (chat == null) {
                Toast.makeText(requireContext(), R.string.chat_details_unavailable, Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (chat.type == "GROUP") {
                val participants = runCatching { viewModel.participants(chat) }.getOrElse { emptyList() }
                if (participants.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.chat_members_unavailable, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val content = layoutInflater.inflate(R.layout.dialog_chat_members, null)
                content.findViewById<TextView>(R.id.chatMembersTitle).text = chat.title
                content.findViewById<TextView>(R.id.chatMembersCount).text =
                    getString(R.string.chat_group_member_count, participants.size)
                val membersList = content.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.chatMembersList)
                membersList.layoutManager = LinearLayoutManager(requireContext())
                val dialog = BottomSheetDialog(requireContext())
                membersList.adapter = ChatMemberAdapter(participants) { user ->
                    dialog.dismiss()
                    openProfile(user.id)
                }
                dialog.setContentView(content)
                dialog.setOnShowListener {
                    dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                        ?.setBackgroundColor(Color.TRANSPARENT)
                }
                dialog.show()
            } else {
                val otherUserId = chat.memberIds.firstOrNull { it != viewModel.currentUserId }
                if (otherUserId == null) {
                    Toast.makeText(requireContext(), R.string.chat_details_unavailable, Toast.LENGTH_SHORT).show()
                } else {
                    openProfile(otherUserId)
                }
            }
        }
    }

    private fun openProfile(userId: Long) {
        findNavController().navigate(R.id.profileFragment, Bundle().apply {
            putLong(ProfileFragment.ARG_PROFILE_USER_ID, userId)
        })
    }

    private fun renderSearchResults() {
        if (_binding == null) return
        val query = searchQuery.trim()
        val filtered = if (query.isBlank()) currentMessages else currentMessages.filter { message ->
            val sharedNews = SharedNewsMessage.decode(message.content)
            message.content.contains(query, ignoreCase = true) ||
                message.attachmentUrl.orEmpty().contains(query, ignoreCase = true) ||
                sharedNews?.title.orEmpty().contains(query, ignoreCase = true) ||
                sharedNews?.description.orEmpty().contains(query, ignoreCase = true)
        }
        binding.searchStatus.visibility = if (query.isNotBlank() && filtered.isEmpty()) View.VISIBLE else View.GONE
        binding.messageScroll.visibility = if (filtered.isEmpty() && query.isNotBlank()) View.GONE else View.VISIBLE
        renderMessages(filtered)
    }

    private fun renderMessages(messages: List<com.example.impulse.domain.model.Message>) {
        val container = binding.messageList
        container.removeAllViews()
        val currentUserId = viewModel.currentUserId
        messages.forEach { message ->
            val mine = message.senderId == currentUserId
            val row = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (10 * resources.displayMetrics.density).toInt()
                }
                gravity = if (mine) Gravity.END else Gravity.START
            }
            val messageColumn = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (resources.displayMetrics.widthPixels * 0.75f).toInt(),
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.VERTICAL
                gravity = if (mine) Gravity.END else Gravity.START
            }
            val sharedNews = SharedNewsMessage.decode(message.content)
            if (sharedNews != null) {
                val cardWidth = (resources.displayMetrics.widthPixels * 0.78f).toInt()
                val card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_shared_news_message, container, false)
                card.layoutParams = LinearLayout.LayoutParams(
                    cardWidth,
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
                messageColumn.layoutParams = LinearLayout.LayoutParams(cardWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
                messageColumn.addView(card)
                messageColumn.addView(createMessageTimestamp(message, mine))
                row.addView(messageColumn)
                container.addView(row)
                return@forEach
            }
            val bubble = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                text = message.content.ifBlank { message.attachmentUrl.orEmpty() }
                setPadding((14 * resources.displayMetrics.density).toInt())
                setTextColor(if (mine) resources.getColor(R.color.color_white, null) else resources.getColor(R.color.text_secondary, null))
                background = ResourcesCompat.getDrawable(
                    resources,
                    if (mine) R.drawable.bg_message_sent else R.drawable.bg_message_received,
                    null
                )
                maxWidth = (resources.displayMetrics.widthPixels * 0.75f).toInt()
                textSize = 15f
            }
            messageColumn.addView(bubble)
            messageColumn.addView(createMessageTimestamp(message, mine))
            row.addView(messageColumn)
            container.addView(row)
        }
        binding.messageScroll.post { binding.messageScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun createMessageTimestamp(
        message: com.example.impulse.domain.model.Message,
        mine: Boolean
    ) = TextView(requireContext()).apply {
        text = DateFormat.getTimeFormat(requireContext()).format(java.util.Date(message.createdAtMillis))
        setTextColor(resources.getColor(R.color.color_gray, null))
        textSize = 11f
        gravity = if (mine) Gravity.END else Gravity.START
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = (3 * resources.displayMetrics.density).toInt()
            if (mine) gravity = Gravity.END else gravity = Gravity.START
        }
    }

    override fun onResume() { super.onResume(); if (chatId > 0) viewModel.refresh() }
    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
