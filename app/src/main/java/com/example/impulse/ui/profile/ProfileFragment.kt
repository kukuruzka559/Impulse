
package com.example.impulse.ui.profile

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.databinding.FragmentProfileBinding
import com.example.impulse.ui.home.EventAdapter
import com.example.impulse.ui.news.NewsAdapter

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels()
    private val user get() = viewModel.getUser()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentProfileBinding.bind(view)

        setupUserInfo()
        setupNews()
        setupEvents()
//        setupTabs()
        showNews()


        binding.profileTabs.addOnTabSelectedListener(
            object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {

                override fun onTabSelected(
                    tab: com.google.android.material.tabs.TabLayout.Tab
                ) {
                    val position = if (tab.position == 0) {
                        showNews()
                    } else {
                        showEvents()


                    }

//                    binding.chatsRecyclerView.adapter =
//                        ChatAdapter(chats)
                }

                override fun onTabUnselected(
                    tab: com.google.android.material.tabs.TabLayout.Tab
                ) {}

                override fun onTabReselected(
                    tab: com.google.android.material.tabs.TabLayout.Tab
                ) {}
            }
        )


    }

    private fun setupUserInfo() {
        binding.apply {
//            ivCurrentUser.setImageResource(user.avatar)
            ivProfileAvatar.setImageResource(user.avatar)

            tvProfileName.text = user.fullName
            tvProfileDescription.text = user.description

            tvFollowingCount.text = user.following.size.toString()
            tvFollowersCount.text = user.followers.size.toString()
        }
    }

//    private fun setupNews() {
//        binding.rvProfileNews.apply {
//            layoutManager = LinearLayoutManager(requireContext())
//            adapter = ProfileNewsAdapter(
//                newsList = user.news,
//                authorAvatar = user.avatar
//            )
//            setHasFixedSize(false)
//        }
//    }

    private fun setupNews() {
        val userNews = viewModel.getNews(user.id)

        binding.rvProfileNews.apply {
            layoutManager = LinearLayoutManager(requireContext())

            adapter = NewsAdapter(
                newsList = userNews,
                showEditButton = true
            )

            setHasFixedSize(false)
        }
    }


    private fun setupEvents() {
        binding.rvProfileEvents.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = EventAdapter(
                events = viewModel.getEvents(user.id),
                showEditButton = true
            )
            setHasFixedSize(false)
        }
    }

//    private fun setupTabs() {
//        showNews()
//
//
//
//        binding.tvNewsTab.setOnClickListener {
//            showNews()
//        }
//
//        binding.tvEventsTab.setOnClickListener {
//            showEvents()
//        }
//    }

    private fun showNews() {
        binding.rvProfileNews.visibility = View.VISIBLE
        binding.rvProfileEvents.visibility = View.GONE

//        binding.tvNewsTab.setTextColor(
//            requireContext().getColor(R.color.color_accent_blue)
//        )
//
//        binding.tvEventsTab.setTextColor(
//            requireContext().getColor(R.color.color_gray)
//        )
//
//        moveIndicator(binding.tvNewsTab)
    }

    private fun showEvents() {
        binding.rvProfileNews.visibility = View.GONE
        binding.rvProfileEvents.visibility = View.VISIBLE

//        binding.tvNewsTab.setTextColor(
//            requireContext().getColor(R.color.color_gray)
//        )
//
//        binding.tvEventsTab.setTextColor(
//            requireContext().getColor(R.color.color_accent_blue)
//        )
//
//        moveIndicator(binding.tvEventsTab)
    }

    private fun moveIndicator(target: View) {
        binding.profileTabs.post {
            val targetCenter = target.x + target.width / 2f
            val parentCenter = binding.profileTabs.width / 2f

//            binding.tabIndicator.translationX =
//                targetCenter - parentCenter
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
