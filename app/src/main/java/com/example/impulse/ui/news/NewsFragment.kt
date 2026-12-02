package com.example.impulse.ui.news


import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse

.R
import com.example.impulse

.adapter.NewsAdapter
import com.example.impulse

.data.model.News
import com.example.impulse

.databinding.FragmentNewsBinding

class NewsFragment : Fragment(R.layout.fragment_news) {

    private var _binding: FragmentNewsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentNewsBinding.bind(view)

        val news = listOf(
            News(
                "Вечер без гаджетов — только мы, ковёр и пазл",
                "Вечер без гаджетов — только мы, ковёр и пазл с сюжетом про большой ковчег. Главная идея заключалась в том, чтобы провести время вместе.",
                "Антон Горкин",
                432,
                R.drawable.news_placeholder
            ),
            News(
                "Волонтёры провели экологическую акцию",
                "Участники мероприятия помогли сделать город чище.",
                "Мария Иванова",
                128,
                R.drawable.news_placeholder
            )
        )

        binding.newsRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.newsRecyclerView.adapter =
            NewsAdapter(news)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
