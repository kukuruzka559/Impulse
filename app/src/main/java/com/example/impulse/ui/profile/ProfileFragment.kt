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
import com.bumptech.glide.Glide
import com.example.impulse.R
import com.example.impulse.databinding.FragmentProfileBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.home.EventAdapter
import com.example.impulse.ui.news.NewsAdapter
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(R.layout.fragment_profile) {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentProfileBinding.bind(view)
        binding.rvProfileNews.layoutManager = LinearLayoutManager(requireContext())
        binding.rvProfileEvents.layoutManager = LinearLayoutManager(requireContext())

        binding.profileTabs.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                showTab(tab.position)
            }
            override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab) = Unit
            override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab) = Unit
        })
        showTab(binding.profileTabs.selectedTabPosition.coerceAtLeast(0))

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.user.collect { state ->
                        when (state) {
                            is ScreenState.Success -> binding.apply {
                                tvProfileName.text = state.data.fullName
                                tvProfileDescription.text = state.data.description.orEmpty()
                                tvFollowingCount.text = state.data.followingCount.toString()
                                tvFollowersCount.text = state.data.followersCount.toString()
                                Glide.with(ivProfileAvatar).load(state.data.avatarUrl)
                                    .placeholder(R.drawable.ic_avatar_placeholder)
                                    .error(R.drawable.ic_avatar_placeholder)
                                    .into(ivProfileAvatar)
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
                        binding.rvProfileNews.adapter = NewsAdapter(items, showEditButton = false)
                    }
                }
                launch {
                    viewModel.events.collect { state ->
                        val items = when (state) {
                            is ScreenState.Success -> state.data
                            is ScreenState.Error -> state.cachedData.orEmpty()
                            else -> emptyList()
                        }
                        binding.rvProfileEvents.adapter = EventAdapter(items)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun showTab(position: Int) {
        if (_binding == null) return
        binding.rvProfileNews.visibility = if (position == 0) View.VISIBLE else View.GONE
        binding.rvProfileEvents.visibility = if (position == 0) View.GONE else View.VISIBLE
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
