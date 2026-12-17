package com.example.impulse.ui.news

import androidx.lifecycle.ViewModel
import com.example.impulse.data.model.News
import com.example.impulse.data.source.fake.MockNews

class NewsViewModel : ViewModel() {
    fun getNews(): List<News> = MockNews.allNews
}
