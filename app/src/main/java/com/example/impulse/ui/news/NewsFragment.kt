package com.example.impulse.ui.news

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.databinding.FragmentNewsBinding
import com.example.impulse.domain.model.News
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.chat.ChatViewModel
import com.example.impulse.ui.profile.ProfileFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class NewsFragment : Fragment(R.layout.fragment_news) {
    private var _binding: FragmentNewsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NewsViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()
    private var newsAdapter: NewsAdapter? = null
    private var sort = NewsSort.NEWEST
    private var currentNews: List<News> = emptyList()
    private var followingFeed = false
    private var followingState: ScreenState<Set<Long>> = ScreenState.Loading
    private var searchQuery = ""

    private enum class NewsSort { NEWEST, POPULAR, OLDEST }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNewsBinding.bind(view)
        binding.rvNews.layoutManager = LinearLayoutManager(requireContext())
        newsAdapter = NewsAdapter(
            newsList = emptyList(),
            onLike = { viewModel.toggleLike(it.id) },
            onComments = ::openNewsDetail,
            onNewsClick = ::openNewsDetail,
            onAuthorClick = ::openAuthorProfile,
            onShare = ::chooseChatForNews
        )
        binding.rvNews.adapter = newsAdapter
        sort = savedInstanceState?.getString("newsSort")?.let { name ->
            NewsSort.entries.firstOrNull { it.name == name }
        } ?: sort
        followingFeed = savedInstanceState?.getBoolean("followingFeed") ?: followingFeed
        searchQuery = savedInstanceState?.getString("newsSearchQuery").orEmpty()
        binding.feedMode.check(if (followingFeed) R.id.feedFollowing else R.id.feedAll)
        binding.feedMode.addOnButtonCheckedListener { _, checkedId, checked ->
            if (checked) {
                followingFeed = checkedId == R.id.feedFollowing
                if (followingFeed) viewModel.refreshFollowing()
                renderNews()
                binding.rvNews.scrollToPosition(0)
            }
        }
        binding.feedStatus.setOnClickListener { if (followingFeed) viewModel.refreshFollowing() }
        binding.filterNews.setOnClickListener { showSortOptions() }
        updateSortLabel()
        if (followingFeed) viewModel.refreshFollowing()
        binding.fabCreateNews.setOnClickListener {
            findNavController().navigate(R.id.action_newsFragment_to_createNewsFragment)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.news.collect { state ->
                        val items = when (state) {
                            is ScreenState.Success -> state.data
                            is ScreenState.Error -> state.cachedData.orEmpty()
                            else -> emptyList()
                        }
                        currentNews = items
                        renderNews()
                        if (state is ScreenState.Error) Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                    }
                }
                launch {
                    viewModel.following.collect { state ->
                        followingState = state
                        if (followingFeed) renderNews()
                    }
                }
                launch {
                    viewModel.commentError.collect { error ->
                        if (error != null) Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        if (_binding != null) {
            renderNews()
            binding.rvNews.scrollToPosition(0)
        }
    }

    val currentSearchQuery: String
        get() = searchQuery

    private fun showSortOptions() {
        val content = layoutInflater.inflate(R.layout.dialog_news_sort, null)
        val options = content.findViewById<android.widget.RadioGroup>(R.id.newsSortOptions)
        val selectedOption = when (sort) {
            NewsSort.NEWEST -> R.id.sortNewest
            NewsSort.POPULAR -> R.id.sortPopular
            NewsSort.OLDEST -> R.id.sortOldest
        }
        options.check(selectedOption)

        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setView(content)
            .setBackground(androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setNegativeButton(R.string.action_cancel, null)
            .create()

        options.setOnCheckedChangeListener { _, checkedId ->
            sort = when (checkedId) {
                R.id.sortNewest -> NewsSort.NEWEST
                R.id.sortPopular -> NewsSort.POPULAR
                R.id.sortOldest -> NewsSort.OLDEST
                else -> return@setOnCheckedChangeListener
            }
            updateSortLabel()
            renderNews()
            binding.rvNews.scrollToPosition(0)
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun updateSortLabel() {
        binding.filterNews.setText(when (sort) {
            NewsSort.NEWEST -> R.string.news_sort_newest
            NewsSort.POPULAR -> R.string.news_sort_popular
            NewsSort.OLDEST -> R.string.news_sort_oldest
        })
    }

    private fun renderNews() {
        val visibleNews = if (followingFeed) {
            when (val state = followingState) {
                is ScreenState.Success -> currentNews.filter { it.authorId in state.data }
                else -> emptyList()
            }
        } else currentNews
        val query = searchQuery.trim()
        val matchingNews = if (query.isBlank()) visibleNews else visibleNews.filter { news ->
            news.title.contains(query, ignoreCase = true) ||
                news.description.contains(query, ignoreCase = true) ||
                news.author.contains(query, ignoreCase = true)
        }

        val status = when {
            followingFeed && followingState is ScreenState.Loading -> "Загрузка подписок…"
            followingFeed && followingState is ScreenState.Error ->
                (followingState as ScreenState.Error<Set<Long>>).message + "\\nНажми, чтобы повторить"
            followingFeed && followingState is ScreenState.Success &&
                (followingState as ScreenState.Success<Set<Long>>).data.isEmpty() ->
                "Ты пока ни на кого не подписана"
            followingFeed && followingState is ScreenState.Success && visibleNews.isEmpty() ->
                "У твоих подписок пока нет новостей"
            matchingNews.isEmpty() && query.isNotBlank() -> "По запросу «$query» ничего не найдено"
            matchingNews.isEmpty() -> "Новостей пока нет"
            else -> null
        }
        binding.feedStatus.text = status.orEmpty()
        binding.feedStatus.visibility = if (status == null) View.GONE else View.VISIBLE
        binding.feedStatus.isClickable = followingFeed && followingState is ScreenState.Error

        val sorted = when (sort) {
            NewsSort.NEWEST -> matchingNews.sortedWith(
                compareByDescending<News> { it.createdAtMillis }.thenByDescending { it.id }
            )
            NewsSort.OLDEST -> matchingNews.sortedWith(
                compareBy<News> { it.createdAtMillis }.thenBy { it.id }
            )
            NewsSort.POPULAR -> matchingNews.sortedWith(
                compareByDescending<News> { it.likes }.thenByDescending { it.createdAtMillis }.thenByDescending { it.id }
            )
        }
        newsAdapter?.submitList(sorted)
    }

    private fun openAuthorProfile(userId: Long) {
        if (findNavController().currentDestination?.id != R.id.newsFragment) return
        findNavController().navigate(R.id.profileFragment, Bundle().apply {
            putLong(ProfileFragment.ARG_PROFILE_USER_ID, userId)
        })
    }

    private fun openNewsDetail(news: News) {
        if (findNavController().currentDestination?.id != R.id.newsFragment) return
        findNavController().navigate(
            R.id.action_global_newsDetailFragment,
            Bundle().apply { putLong(NewsDetailFragment.ARG_NEWS_ID, news.id) }
        )
    }

    private fun chooseChatForNews(news: News) {
        NewsShareSheet(this, chatViewModel, binding.root).show(news)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("newsSort", sort.name)
        outState.putBoolean("followingFeed", followingFeed)
        outState.putString("newsSearchQuery", searchQuery)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        if (followingFeed) viewModel.refreshFollowing()
    }

    override fun onDestroyView() {
        newsAdapter = null
        _binding = null
        super.onDestroyView()
    }
}

