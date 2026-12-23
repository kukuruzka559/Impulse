package com.example.impulse.ui.profile

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import android.content.res.ColorStateList
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.databinding.FragmentProfileBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.home.EventAdapter
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.ui.news.NewsDetailFragment
import com.example.impulse.ui.news.NewsAdapter
import com.example.impulse.ui.news.NewsShareSheet
import com.example.impulse.ui.chat.ChatViewModel
import com.example.impulse.ui.map.MapFragment
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.Event
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(R.layout.fragment_profile) {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()
    private var renderedFollowing: Boolean? = null
    private var displayedUserId: Long? = null
    private var ownProfile = false
    private var newsAdapter: NewsAdapter? = null
    private var eventsAdapter: EventAdapter? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentProfileBinding.bind(view)
        binding.rvProfileNews.layoutManager = LinearLayoutManager(requireContext())
        binding.rvProfileEvents.layoutManager = LinearLayoutManager(requireContext())
        newsAdapter = NewsAdapter(
            emptyList(),
            showEditButton = ownProfile,
            onLike = ::likeNews,
            onComments = ::openNewsDetail,
            onAuthorClick = ::openProfile,
            onEdit = ::editNews,
            onNewsClick = ::openNewsDetail,
            onShare = { news -> NewsShareSheet(this, chatViewModel, binding.root).show(news) }
        ).also { binding.rvProfileNews.adapter = it }
        eventsAdapter = EventAdapter(
            emptyList(),
            showEditButton = ownProfile,
            onAuthorClick = ::openProfile,
            onEdit = ::editEvent,
            onAddToCalendar = ::addEventToCalendar,
            onShowOnMap = ::showEventOnMap,
            onShare = { event -> NewsShareSheet(this, chatViewModel, binding.root).show(event) }
        ).also { binding.rvProfileEvents.adapter = it }

        binding.profileTabs.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                showTab(tab.position)
            }
            override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab) = Unit
            override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab) = Unit
        })
        binding.btnSendMessage.visibility = View.GONE
        binding.btnSendMessage.setOnClickListener {
            openPrivateChat()
        }
        binding.btnFollow.setOnClickListener { viewModel.toggleFollow() }
        binding.btnFollowing.setOnClickListener { openUserList(following = true) }
        binding.btnFollowers.setOnClickListener { openUserList(following = false) }
        showTab(binding.profileTabs.selectedTabPosition.coerceAtLeast(0))

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.user.collect { state ->
                        when (state) {
                            is ScreenState.Success -> binding.apply {
                                displayedUserId = state.data.id
                                tvProfileName.text = state.data.fullName
                                tvProfileDescription.text = state.data.description.orEmpty()
                                tvFollowingCount.text = state.data.followingCount.toString()
                                tvFollowersCount.text = state.data.followersCount.toString()
                                ivProfileAvatar.loadImpulseImage(state.data.avatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
                            }
                            is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.news.collect { state ->
                        val items = when (state) {
                            is ScreenState.Success -> state.data
                            is ScreenState.Error -> state.cachedData.orEmpty()
                            else -> emptyList()
                        }
                        newsAdapter?.submitList(items)
                    }
                }
                launch {
                    viewModel.events.collect { state ->
                        val items = when (state) {
                            is ScreenState.Success -> state.data
                            is ScreenState.Error -> state.cachedData.orEmpty()
                            else -> emptyList()
                        }
                        eventsAdapter?.submitList(items)
                    }
                }
                launch {
                    viewModel.isOwnProfile.collect { isOwn ->
                        ownProfile = isOwn
                        newsAdapter?.setShowEditButton(isOwn)
                        eventsAdapter?.setShowEditButton(isOwn)
                        (activity as? com.example.impulse.MainActivity)?.setProfileEditButtonVisible(isOwn)
                        binding.btnSendMessage.visibility = if (isOwn) View.GONE else View.VISIBLE
                        binding.btnFollow.visibility = if (isOwn) View.GONE else View.VISIBLE
                    }
                }
                launch {
                    viewModel.isFollowing.collect { following -> renderFollowButton(following) }
                }
                launch {
                    viewModel.followLoading.collect { binding.btnFollow.isEnabled = !it }
                }
                launch {
                    viewModel.actionError.collect { message ->
                        if (message != null) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val profileId = arguments?.getLong(ARG_PROFILE_USER_ID, -1L)?.takeIf { it > 0L }
        viewModel.loadProfile(profileId)
    }

    private fun openProfile(userId: Long) {
        findNavController().navigate(R.id.profileFragment, Bundle().apply { putLong(ARG_PROFILE_USER_ID, userId) })
    }

    private fun openPrivateChat() {
        val userId = displayedUserId?.takeIf { it > 0L && !ownProfile } ?: return
        val navController = findNavController()
        val profileEntry = navController.currentBackStackEntry ?: return
        binding.btnSendMessage.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val chat = viewModel.createPrivateChat(userId)
                if (navController.currentBackStackEntry == profileEntry) {
                    navController.navigate(R.id.conversationFragment, Bundle().apply {
                        putLong("chatId", chat.id)
                        putString("chatTitle", chat.title)
                    })
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (isAdded && navController.currentBackStackEntry == profileEntry) {
                    Toast.makeText(
                        requireContext(),
                        error.message?.takeIf(String::isNotBlank) ?: getString(R.string.chat_open_failed),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                _binding?.btnSendMessage?.isEnabled = true
            }
        }
    }

    private fun openNewsDetail(news: News) {
        findNavController().navigate(
            R.id.action_global_newsDetailFragment,
            Bundle().apply { putLong(NewsDetailFragment.ARG_NEWS_ID, news.id) }
        )
    }

    private fun likeNews(news: News) {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { viewModel.toggleLike(news.id) }
                .onFailure { error ->
                    if (isAdded) Toast.makeText(
                        requireContext(),
                        error.message?.takeIf(String::isNotBlank) ?: "Не удалось поставить отметку «Нравится».",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }

    private fun addEventToCalendar(event: Event) {
        if (event.authorId == viewModel.currentUserId) {
            Toast.makeText(requireContext(), R.string.event_own_join_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching { viewModel.addEventToCalendar(event.id) }
            if (!isAdded) return@launch
            val message = if (result.isSuccess) R.string.event_joined else R.string.event_join_failed
            Toast.makeText(requireContext(), result.exceptionOrNull()?.message ?: getString(message), Toast.LENGTH_LONG).show()
        }
    }

    private fun showEventOnMap(event: Event) {
        if (event.latitude == null || event.longitude == null) {
            Toast.makeText(requireContext(), R.string.event_no_coordinates, Toast.LENGTH_SHORT).show()
            return
        }
        findNavController().navigate(R.id.mapFragment, Bundle().apply {
            putLong(MapFragment.ARG_EVENT_ID, event.id)
        })
    }

    private fun editNews(news: News) {
        if (!ownProfile) return
        findNavController().navigate(R.id.createNewsFragment, Bundle().apply {
            putLong("newsId", news.id); putString("newsTitle", news.title)
            putString("newsContent", news.description); putString("newsImageUrl", news.imageUrl)
        })
    }

    private fun editEvent(event: Event) {
        if (!ownProfile) return
        findNavController().navigate(R.id.createEventFragment, Bundle().apply {
            putLong("eventId", event.id); putString("eventTitle", event.title)
            putString("eventDescription", event.description); putLong("eventStart", event.startAtMillis)
            putLong("eventEnd", event.endAtMillis); putString("eventLocation", event.location)
            putString("eventVisibility", event.visibility); putString("eventImageUrl", event.imageUrl)
        })
    }

    private fun openUserList(following: Boolean) {
        val id = displayedUserId ?: return
        findNavController().navigate(R.id.profileUserListFragment, Bundle().apply {
            putLong(ProfileUserListFragment.ARG_OWNER_ID, id)
            putBoolean(ProfileUserListFragment.ARG_FOLLOWING, following)
            putBoolean(ProfileUserListFragment.ARG_SHOW_UNFOLLOW, following && ownProfile)
        })
    }

    private fun renderFollowButton(following: Boolean) {
        if (_binding == null) return
        val button = binding.btnFollow
        val changed = renderedFollowing != null && renderedFollowing != following
        renderedFollowing = following
        fun applyStyle() {
            button.text = if (following) "Отписаться" else "Подписаться"
            button.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), if (following) R.color.color_background_light_gray else R.color.color_accent_blue)
            )
            button.setTextColor(ContextCompat.getColor(requireContext(), if (following) R.color.color_dark_gray else R.color.color_white))
            button.icon = if (following) null else ContextCompat.getDrawable(requireContext(), R.drawable.ic_add)
            button.iconTint = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), if (following) R.color.color_dark_gray else R.color.color_white))
        }
        if (!changed) {
            applyStyle()
            return
        }
        button.animate().cancel()
        button.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).withEndAction {
            if (_binding != null) {
                applyStyle()
                button.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }
        }.start()
    }

    private fun showTab(position: Int) {
        if (_binding == null) return
        binding.rvProfileNews.visibility = if (position == 0) View.VISIBLE else View.GONE
        binding.rvProfileEvents.visibility = if (position == 0) View.GONE else View.VISIBLE
    }

    override fun onDestroyView() {
        renderedFollowing = null
        displayedUserId = null
        newsAdapter = null
        eventsAdapter = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val ARG_PROFILE_USER_ID = "profileUserId"
    }
}
