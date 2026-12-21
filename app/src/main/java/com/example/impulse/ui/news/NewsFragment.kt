package com.example.impulse.ui.news

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class NewsFragment : Fragment(R.layout.fragment_news) {
    private var _binding: FragmentNewsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NewsViewModel by viewModels()
    private var commentsJob: Job? = null
    private var sort = NewsSort.NEWEST
    private var currentNews: List<News> = emptyList()

    private enum class NewsSort { NEWEST, POPULAR, OLDEST }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNewsBinding.bind(view)
        binding.rvNews.layoutManager = LinearLayoutManager(requireContext())
        sort = savedInstanceState?.getString("newsSort")?.let { name ->
            NewsSort.entries.firstOrNull { it.name == name }
        } ?: sort
        binding.filterNews.setOnClickListener { showSortOptions() }
        updateSortLabel()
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
                    viewModel.commentError.collect { error ->
                        if (error != null) Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun showSortOptions() {
        val options = arrayOf("Сначала новые", "Популярные", "Сначала старые")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Сортировка")
            .setSingleChoiceItems(options, sort.ordinal) { dialog, index ->
                sort = NewsSort.entries[index]
                updateSortLabel()
                renderNews()
                binding.rvNews.scrollToPosition(0)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun updateSortLabel() {
        binding.sortLabel.text = when (sort) {
            NewsSort.NEWEST -> "Сначала новые"
            NewsSort.OLDEST -> visibleNews.sortedWith(
                compareBy<News> { it.createdAtMillis }.thenBy { it.id }
            )
            NewsSort.POPULAR -> "Популярные"
            NewsSort.OLDEST -> "Сначала старые"
        }
    }

    private fun renderNews() {
        val sorted = when (sort) {
            NewsSort.NEWEST -> currentNews.sortedWith(
                compareByDescending<News> { it.createdAtMillis }.thenByDescending { it.id }
            )
            NewsSort.POPULAR -> currentNews.sortedWith(
                compareByDescending<News> { it.likes }.thenByDescending { it.createdAtMillis }.thenByDescending { it.id }
            )
        }
        binding.rvNews.adapter = NewsAdapter(
            newsList = sorted,
            onLike = { viewModel.toggleLike(it.id) },
            onComments = ::showComments
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("newsSort", sort.name)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun showComments(news: News) {
        val density = resources.displayMetrics.density
        val padding = (16 * density).toInt()
        val root = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, 0, padding, 0)
        }
        val scroll = ScrollView(requireContext())
        val commentsContainer = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(commentsContainer)
        root.addView(scroll, LinearLayout.LayoutParams(-1, (300 * density).toInt()))
        val input = EditText(requireContext()).apply {
            hint = "Комментарий"
            gravity = Gravity.TOP
            minLines = 2
        }
        root.addView(input, LinearLayout.LayoutParams(-1, -2))

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Комментарии")
            .setView(root)
            .setNegativeButton("Закрыть", null)
            .setPositiveButton("Отправить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val content = input.text?.toString()?.trim().orEmpty()
                if (content.isBlank()) {
                    input.error = "Введите комментарий"
                    return@setOnClickListener
                }
                viewModel.addComment(news.id, content) { success -> if (success) input.setText("") }
            }
        }

        commentsJob?.cancel()
        commentsJob = viewLifecycleOwner.lifecycleScope.launch {
            viewModel.observeComments(news.id).collect { comments ->
                commentsContainer.removeAllViews()
                comments.forEach { comment ->
                    commentsContainer.addView(TextView(requireContext()).apply {
                        text = "${comment.authorName}: ${comment.content}"
                        setPadding(0, padding / 2, 0, padding / 2)
                    })
                }
            }
        }
        dialog.setOnDismissListener { commentsJob?.cancel(); commentsJob = null }
        dialog.show()
        viewModel.refreshComments(news.id)
    }

    override fun onDestroyView() {
        commentsJob?.cancel()
        commentsJob = null
        _binding = null
        super.onDestroyView()
    }
}
