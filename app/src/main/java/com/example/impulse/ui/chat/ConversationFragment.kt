package com.example.impulse.ui.chat

import android.os.Bundle
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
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
import androidx.activity.result.contract.ActivityResultContracts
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
import com.example.impulse.ui.map.MapFragment
import com.example.impulse.ui.news.NewsDetailFragment
import com.example.impulse.ui.profile.ProfileFragment
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.example.impulse.ui.chat.adapter.ChatMemberAdapter
import com.example.impulse.ui.chat.adapter.ContactAdapter
import com.example.impulse.data.remote.upload.toUploadPart
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

class ConversationFragment : Fragment(R.layout.fragment_conversation) {
    private var _binding: FragmentConversationBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ConversationViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()
    private val chatId get() = arguments?.getLong("chatId", -1L) ?: -1L
    val currentChat get() = viewModel.chat.value
    private var currentMessages: List<com.example.impulse.domain.model.Message> = emptyList()
    private var searchQuery = ""
    private var senderNames: Map<Long, String> = emptyMap()
    private var senderNamesChatId = -1L
    private var senderNamesMemberIds: List<Long> = emptyList()
    private var groupEditChatId: Long? = null
    private var groupSheetAvatar: ImageView? = null
    private val groupAvatarPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val id = groupEditChatId ?: return@registerForActivityResult
        if (uri == null || !isAdded) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching {
                viewModel.updateGroupImage(id, requireContext().toUploadPart(uri))
            }
            result.onSuccess {
                val updated = viewModel.chat.value
                groupSheetAvatar?.loadImpulseImage(updated?.avatarUrl, R.drawable.ic_users, circleCrop = true)
            }.onFailure {
                Toast.makeText(requireContext(), it.message ?: getString(R.string.chat_group_image_upload_failed), Toast.LENGTH_LONG).show()
            }
        }
    }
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
                        if (chat?.type == "GROUP") {
                            val memberIds = chat.memberIds.distinct().sorted()
                            if (senderNamesChatId != chat.id || senderNamesMemberIds != memberIds) {
                                senderNamesChatId = chat.id
                                senderNamesMemberIds = memberIds
                                viewLifecycleOwner.lifecycleScope.launch {
                                    val names = runCatching { viewModel.participants(chat) }
                                        .getOrDefault(emptyList())
                                        .associate { user ->
                                            user.id to user.fullName.trim().ifBlank {
                                                getString(R.string.chat_message_sender_fallback, user.id)
                                            }
                                        }
                                    if (_binding != null && viewModel.chat.value?.id == chat.id) {
                                        senderNames = names
                                        renderSearchResults()
                                    }
                                }
                            }
                        } else {
                            senderNamesChatId = -1L
                            senderNamesMemberIds = emptyList()
                            senderNames = emptyMap()
                        }
                        (activity as? com.example.impulse.MainActivity)?.updateConversationToolbar(
                            title = chat?.title ?: currentConversationTitle,
                            subtitle = if (chat?.type == "GROUP") requireContext().resources.getQuantityString(
                                R.plurals.chat_group_member_count,
                                chat.memberIds.size,
                                chat.memberIds.size
                            ) else null,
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
                showGroupMembers(chat)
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

    private fun showGroupMembers(chat: com.example.impulse.domain.model.Chat, startInManagementMode: Boolean = false) {
        viewLifecycleOwner.lifecycleScope.launch {
            val currentChat = viewModel.resolveChat(chat.id) ?: chat
            val participants = runCatching { viewModel.participants(currentChat) }.getOrElse { emptyList() }
            if (participants.isEmpty()) {
                Toast.makeText(requireContext(), R.string.chat_members_unavailable, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val content = layoutInflater.inflate(R.layout.dialog_chat_members, FrameLayout(requireContext()), false)
            val title = content.findViewById<TextView>(R.id.chatMembersTitle)
            val count = content.findViewById<TextView>(R.id.chatMembersCount)
            val avatar = content.findViewById<ImageView>(R.id.chatMembersAvatar)
            val avatarEditIndicator = content.findViewById<ImageView>(R.id.groupAvatarEditIndicator)
            val membersList = content.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.chatMembersList)
            val editButton = content.findViewById<com.google.android.material.button.MaterialButton>(R.id.editGroupButton)
            val addButton = content.findViewById<com.google.android.material.button.MaterialButton>(R.id.addGroupMembersButton)
            val nameEdit = content.findViewById<android.widget.EditText>(R.id.groupNameEdit)
            val saveNameButton = content.findViewById<com.google.android.material.button.MaterialButton>(R.id.saveGroupNameButton)
            title.text = currentChat.title
            count.text = requireContext().resources.getQuantityString(
                R.plurals.chat_group_member_count,
                participants.size,
                participants.size
            )
            avatar.loadImpulseImage(currentChat.avatarUrl, R.drawable.ic_users, circleCrop = true)
            groupSheetAvatar = avatar
            membersList.layoutManager = LinearLayoutManager(requireContext())
            val dialog = BottomSheetDialog(requireContext())
            val isCreator = currentChat.creatorId == viewModel.currentUserId
            var managementMode = startInManagementMode && isCreator

            fun renderMembers() {
                editButton.visibility = if (isCreator) View.VISIBLE else View.GONE
                editButton.text = getString(if (managementMode) R.string.chat_group_done else R.string.chat_group_manage)
                addButton.visibility = if (managementMode) View.VISIBLE else View.GONE
                nameEdit.visibility = if (managementMode) View.VISIBLE else View.GONE
                saveNameButton.visibility = if (managementMode) View.VISIBLE else View.GONE
                avatarEditIndicator.visibility = if (managementMode) View.VISIBLE else View.GONE
                editButton.setIconResource(if (managementMode) R.drawable.ic_check_circle else R.drawable.ic_edit)
                if (managementMode) nameEdit.setText(currentChat.title)
                membersList.adapter = ChatMemberAdapter(
                    members = participants,
                    creatorId = currentChat.creatorId,
                    managementMode = managementMode,
                    onClick = { user ->
                        dialog.dismiss()
                        openProfile(user.id)
                    },
                    onRemove = { user ->
                        val removeDialog = MaterialAlertDialogBuilder(
                            requireContext(),
                            R.style.ThemeOverlay_Impulse_NewsDialog
                        )
                            .setTitle(R.string.chat_group_remove_title)
                            .setMessage(getString(R.string.chat_group_remove_confirm, user.fullName.trim()))
                            .setNegativeButton(R.string.action_cancel, null)
                            .setPositiveButton(R.string.chat_group_remove_member) { _, _ ->
                                dialog.dismiss()
                                viewLifecycleOwner.lifecycleScope.launch {
                                    runCatching { viewModel.removeGroupMember(currentChat.id, user.id) }
                                        .onSuccess { showGroupMembers(viewModel.chat.value ?: currentChat, startInManagementMode = true) }
                                        .onFailure { error -> Toast.makeText(requireContext(), error.message, Toast.LENGTH_LONG).show() }
                                }
                            }
                            .create()
                        removeDialog.setOnShowListener {
                            removeDialog.findViewById<TextView>(android.R.id.message)?.apply {
                                gravity = Gravity.CENTER_VERTICAL
                                minHeight = (56 * resources.displayMetrics.density).toInt()
                            }
                            removeDialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
                                ?.setTextColor(requireContext().getColor(R.color.color_danger))
                        }
                        removeDialog.show()
                    }
                )
            }

            editButton.setOnClickListener {
                managementMode = !managementMode
                renderMembers()
            }
            saveNameButton.setOnClickListener {
                val newTitle = nameEdit.text?.toString().orEmpty().trim()
                if (newTitle.isBlank()) {
                    nameEdit.error = getString(R.string.chat_group_name_required)
                    return@setOnClickListener
                }
                saveNameButton.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    runCatching { viewModel.updateGroupTitle(currentChat.id, newTitle) }
                        .onSuccess {
                            dialog.dismiss()
                            Toast.makeText(requireContext(), R.string.chat_group_name_updated, Toast.LENGTH_SHORT).show()
                            showGroupMembers(viewModel.chat.value ?: currentChat, startInManagementMode = true)
                        }
                        .onFailure { error ->
                            saveNameButton.isEnabled = true
                            Toast.makeText(requireContext(), error.message, Toast.LENGTH_LONG).show()
                        }
                }
            }
            avatar.setOnClickListener {
                if (managementMode) {
                    groupEditChatId = currentChat.id
                    groupAvatarPicker.launch("image/*")
                }
            }
            addButton.setOnClickListener {
                dialog.dismiss()
                openAddGroupMembers(currentChat)
            }
            dialog.setContentView(content)
            dialog.setOnShowListener {
                dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                    ?.setBackgroundColor(Color.TRANSPARENT)
            }
            dialog.setOnDismissListener { groupSheetAvatar = null }
            renderMembers()
            dialog.show()
        }
    }

    private fun openAddGroupMembers(chat: com.example.impulse.domain.model.Chat) {
        val content = layoutInflater.inflate(R.layout.dialog_add_chat_members, FrameLayout(requireContext()), false)
        val search = content.findViewById<android.widget.EditText>(R.id.groupMemberSearch)
        val list = content.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.groupMemberSearchResults)
        val existingIds = chat.memberIds.toSet()
        val dialog = BottomSheetDialog(requireContext())
        list.layoutManager = LinearLayoutManager(requireContext())
        val status = content.findViewById<TextView>(R.id.groupMemberSearchStatus)
        val progress = content.findViewById<android.widget.ProgressBar>(R.id.groupMemberSearchProgress)
        var addingContact = false
        val adapter = ContactAdapter(emptyList(), showAddAction = true) click@{ contact, _ ->
            if (addingContact) return@click
            addingContact = true
            list.isEnabled = false
            status.visibility = View.VISIBLE
            status.setText(R.string.chat_group_add_loading)
            progress.visibility = View.VISIBLE
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching { viewModel.addGroupMember(chat.id, contact.id) }
                    .onSuccess {
                        dialog.dismiss()
                        showGroupMembers(viewModel.chat.value ?: chat, startInManagementMode = true)
                    }
                    .onFailure { error ->
                        addingContact = false
                        list.isEnabled = true
                        progress.visibility = View.GONE
                        status.setText(R.string.chat_group_add_failed)
                        Toast.makeText(requireContext(), error.message, Toast.LENGTH_LONG).show()
                    }
            }
        }
        list.adapter = adapter
        var searchJob: kotlinx.coroutines.Job? = null
        val contactsJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                chatViewModel.contacts.collect { state ->
                    val query = search.text?.toString().orEmpty().trim()
                    val loading = state is ScreenState.Loading
                    progress.visibility = if (loading) View.VISIBLE else View.GONE
                    val contacts = when (state) {
                        is ScreenState.Success -> state.data
                        is ScreenState.Error -> state.cachedData.orEmpty()
                        else -> emptyList()
                    }
                    val available = contacts.filter { contact ->
                        contact.id != viewModel.currentUserId && contact.id !in existingIds &&
                            (query.isBlank() || contact.name.contains(query, ignoreCase = true))
                    }
                    if (!loading) adapter.submitContacts(available)
                    val emptyMessage = when {
                        loading -> getString(R.string.chat_group_search_loading)
                        state is ScreenState.Error && available.isEmpty() -> state.message
                        available.isEmpty() -> getString(R.string.chat_group_search_empty)
                        else -> null
                    }
                    status.text = emptyMessage
                    status.visibility = if (emptyMessage == null) View.GONE else View.VISIBLE
                }
            }
        }
        search.doAfterTextChanged { text ->
            val query = text?.toString().orEmpty().trim()
            searchJob?.cancel()
            if (query.isBlank()) {
                chatViewModel.searchContacts()
            } else {
                searchJob = viewLifecycleOwner.lifecycleScope.launch {
                    delay(250.milliseconds)
                    chatViewModel.searchContacts(query)
                }
            }
        }
        dialog.setContentView(content)
        dialog.setOnDismissListener {
            searchJob?.cancel()
            contactsJob.cancel()
        }
        dialog.show()
        chatViewModel.searchContacts()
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
            if (viewModel.chat.value?.type == "GROUP" && !mine) {
                messageColumn.addView(createSenderName(message.senderId))
            }
            if (sharedNews != null) {
                val cardWidth = (resources.displayMetrics.widthPixels * 0.78f).toInt()
                val card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_shared_news_message, container, false)
                card.layoutParams = LinearLayout.LayoutParams(
                    cardWidth,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                card.findViewById<TextView>(R.id.sharedNewsLabel).text =
                    getString(if (sharedNews.isEvent) R.string.event_shared_preview else R.string.news_shared_preview)
                card.findViewById<TextView>(R.id.sharedNewsTitle).text = sharedNews.title
                card.findViewById<TextView>(R.id.sharedNewsDescription).text = sharedNews.description
                card.findViewById<ImageView>(R.id.sharedNewsImage).apply {
                    contentDescription = getString(
                        if (sharedNews.isEvent) R.string.event_shared_preview else R.string.news_shared_preview
                    )
                    if (sharedNews.imageUrl.isNullOrBlank()) {
                        visibility = View.GONE
                    } else {
                        visibility = View.VISIBLE
                        loadImpulseImage(
                            sharedNews.imageUrl,
                            if (sharedNews.isEvent) R.drawable.event_placeholder else R.drawable.news_placeholder
                        )
                    }
                }
                card.setOnClickListener {
                    if (sharedNews.isEvent) {
                        findNavController().navigate(
                            R.id.mapFragment,
                            Bundle().apply { putLong(MapFragment.ARG_EVENT_ID, sharedNews.id) }
                        )
                    } else {
                        findNavController().navigate(
                            R.id.action_global_newsDetailFragment,
                            Bundle().apply { putLong(NewsDetailFragment.ARG_NEWS_ID, sharedNews.id) }
                        )
                    }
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

    private fun createSenderName(senderId: Long) = TextView(requireContext()).apply {
        text = senderNames[senderId]
            ?: getString(R.string.chat_message_sender_fallback, senderId)
        setTextColor(resources.getColor(R.color.color_accent_blue, null))
        textSize = 12f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = (3 * resources.displayMetrics.density).toInt()
        }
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
