package com.example.impulse.ui.news

import android.content.Intent
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.chat.ChatViewModel
import com.example.impulse.ui.chat.SharedNewsMessage
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class NewsShareSheet(
    private val fragment: Fragment,
    private val chatViewModel: ChatViewModel,
    private val blurTarget: View
) {
    fun show(news: News) = showContent(
        news.title,
        news.description,
        SharedNewsMessage.encode(news),
        fragment.getString(R.string.news_share_choose_chat),
        fragment.getString(R.string.news_share_sent),
        fragment.getString(R.string.share_news)
    )

    fun show(event: Event) = showContent(
        event.title,
        event.description,
        SharedNewsMessage.encode(event),
        fragment.getString(R.string.event_share_choose_chat),
        fragment.getString(R.string.event_share_sent),
        fragment.getString(R.string.share_event)
    )

    private fun showContent(title: String, description: String, payload: String, sheetTitle: String, sentMessage: String, systemShareTitle: String) {
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val chats = runCatching { chatViewModel.chatsForSharing() }
            if (!fragment.isAdded) return@launch
            chats.onFailure { error ->
                Toast.makeText(
                    fragment.requireContext(),
                    error.message ?: fragment.getString(R.string.news_share_failed),
                    Toast.LENGTH_LONG
                ).show()
            }.onSuccess { showSheet(title, description, payload, sheetTitle, sentMessage, systemShareTitle, it) }
        }
    }

    private fun showSheet(title: String, description: String, payload: String, sheetTitle: String, sentMessage: String, systemShareTitle: String, chats: List<Chat>) {
        val context = fragment.requireContext()
        val content = LayoutInflater.from(context).inflate(R.layout.dialog_news_share, FrameLayout(context), false)
        val dialog = BottomSheetDialog(context)
        dialog.setContentView(content)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val sheetHeight = (fragment.resources.displayMetrics.heightPixels * 0.84f).toInt()
        dialog.window?.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT, sheetHeight)
        dialog.window?.setGravity(Gravity.BOTTOM)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.behavior.isDraggable = true

        val currentUserId = chatViewModel.currentUserId
        val otherChats = recipientItems(chats, currentUserId)
        val favoriteChat = chats.firstOrNull { chat ->
            chat.type == "PRIVATE" && chat.memberIds.isNotEmpty() && chat.memberIds.all { it == currentUserId }
        }
        val favorite = NewsShareRecipient(
            key = "user:$currentUserId",
            title = fragment.getString(R.string.news_share_favorites),
            initials = "★",
            chatId = favoriteChat?.id,
            userId = if (favoriteChat == null) currentUserId else null
        )
        val selectedRecipients = linkedMapOf<String, NewsShareRecipient>()
        val sendButton = content.findViewById<MaterialButton>(R.id.shareNewsSendButton)
        val subtitle = content.findViewById<TextView>(R.id.shareSheetSubtitle)
        content.findViewById<TextView>(R.id.shareSheetTitle).text = sheetTitle
        val favoriteCheck = content.findViewById<ImageView>(R.id.shareFavoriteCheck)
        val favoriteRow = content.findViewById<View>(R.id.shareFavoriteRow)
        val search = content.findViewById<EditText>(R.id.shareRecipientSearch)
        val recipientsList = content.findViewById<RecyclerView>(R.id.shareRecipientsList)
        var isSearching = false
        var displayedRecipients = otherChats
        lateinit var adapter: NewsShareRecipientAdapter

        fun refreshSelection() {
            adapter.submit(displayedRecipients, selectedRecipients.keys)
            val count = selectedRecipients.size
            subtitle.text = if (count == 0) fragment.getString(R.string.news_share_select_recipients)
            else fragment.getString(R.string.news_share_selected_count, count)
            sendButton.visibility = if (count == 0) View.GONE else View.VISIBLE
            if (count > 0) sendButton.text = fragment.getString(R.string.news_share_send_count, count)
            favoriteCheck.visibility = if (favorite.key in selectedRecipients) View.VISIBLE else View.GONE
        }

        fun selectRecipient(recipient: NewsShareRecipient) {
            if (selectedRecipients.containsKey(recipient.key)) selectedRecipients.remove(recipient.key)
            else selectedRecipients[recipient.key] = recipient
            refreshSelection()
        }

        adapter = NewsShareRecipientAdapter(::selectRecipient)
        recipientsList.layoutManager = LinearLayoutManager(context)
        recipientsList.adapter = adapter
        favoriteRow.setOnClickListener { selectRecipient(favorite) }
        refreshSelection()

        var searchJob: Job? = null
        val contactsJob = fragment.viewLifecycleOwner.lifecycleScope.launch {
            chatViewModel.contacts.collect { state ->
                if (!isSearching || !dialog.isShowing || !fragment.isAdded) return@collect
                val contacts = when (state) {
                    is ScreenState.Success -> state.data
                    is ScreenState.Error -> state.cachedData.orEmpty()
                    else -> emptyList()
                }
                val existingByUser = chats.asSequence()
                    .filter { it.type == "PRIVATE" }
                    .flatMap { chat -> chat.memberIds.filter { it != currentUserId }.map { it to chat } }
                    .distinctBy { it.first }
                    .associate { it.first to it.second }
                displayedRecipients = contacts.map { contact ->
                    val existing = existingByUser[contact.id]
                    NewsShareRecipient(
                        key = "user:${contact.id}",
                        title = contact.name,
                        initials = contact.initials,
                        avatarUrl = existing?.avatarUrl,
                        chatId = existing?.id,
                        userId = contact.id
                    )
                }
                adapter.submit(displayedRecipients, selectedRecipients.keys)
            }
        }
        search.doAfterTextChanged { text ->
            val query = text?.toString().orEmpty().trim()
            isSearching = query.isNotBlank()
            searchJob?.cancel()
            if (isSearching) {
                displayedRecipients = emptyList()
                adapter.submit(displayedRecipients, selectedRecipients.keys)
                searchJob = fragment.viewLifecycleOwner.lifecycleScope.launch {
                    delay(250.milliseconds)
                    chatViewModel.searchContacts(query)
                }
            } else {
                displayedRecipients = otherChats
                adapter.submit(displayedRecipients, selectedRecipients.keys)
            }
        }

        content.findViewById<View>(R.id.shareSheetSystemShare).setOnClickListener {
            val text = listOf(title, description).filter(String::isNotBlank).joinToString("\n\n")
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TITLE, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            fragment.startActivity(Intent.createChooser(intent, systemShareTitle))
        }
        sendButton.setOnClickListener {
            sendButton.isEnabled = false
            fragment.viewLifecycleOwner.lifecycleScope.launch {
                var failed = 0
                var firstFailure: String? = null
                selectedRecipients.values.toList().forEach { recipient ->
                    val result = runCatching {
                        when {
                            recipient.userId != null -> chatViewModel.sendNewsToUser(recipient.userId, payload)
                            recipient.chatId != null -> chatViewModel.sendNewsToChat(recipient.chatId, payload)
                            else -> error("Не выбран получатель")
                        }
                    }
                    result.exceptionOrNull()?.let { error ->
                        failed++
                        if (firstFailure == null) firstFailure = error.message
                    }
                }
                if (dialog.isShowing) dialog.dismiss()
                if (fragment.isAdded) {
                    val message = when {
                        failed == 0 -> sentMessage
                        failed < selectedRecipients.size -> fragment.getString(R.string.news_share_partial, failed, selectedRecipients.size)
                        else -> fragment.getString(R.string.news_share_failed_detail, firstFailure ?: fragment.getString(R.string.news_share_failed))
                    }
                    Toast.makeText(fragment.requireContext(), message, Toast.LENGTH_LONG).show()
                }
            }
        }

        val originalEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurTarget.setRenderEffect(RenderEffect.createBlurEffect(16f, 16f, Shader.TileMode.CLAMP))
            true
        } else false
        dialog.setOnDismissListener {
            searchJob?.cancel()
            contactsJob.cancel()
            if (originalEffect) blurTarget.setRenderEffect(null)
        }
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundResource(android.R.color.transparent)
        }
        dialog.show()
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.peekHeight = sheetHeight
    }

    private fun recipientItems(chats: List<Chat>, currentUserId: Long): List<NewsShareRecipient> {
        val privateUsers = mutableSetOf<Long>()
        return chats.mapNotNull { chat ->
            val otherUserId = chat.memberIds.firstOrNull { it != currentUserId }
            if (chat.type == "PRIVATE" && otherUserId == null) return@mapNotNull null
            if (chat.type == "PRIVATE" && otherUserId != null && !privateUsers.add(otherUserId)) return@mapNotNull null
            val key = if (chat.type == "PRIVATE" && otherUserId != null) "user:$otherUserId" else "chat:${chat.id}"
            NewsShareRecipient(
                key = key,
                title = chat.title.ifBlank { fragment.getString(R.string.chat_default_title) },
                initials = chat.title.trim().split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercase() }.joinToString(""),
                avatarUrl = chat.avatarUrl,
                chatId = chat.id,
                userId = if (chat.type == "PRIVATE") otherUserId else null
            )
        }
    }
}
