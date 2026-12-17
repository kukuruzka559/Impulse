package com.example.impulse.ui.home

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.databinding.FragmentHomeBinding
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.launch

class HomeFragment : Fragment(R.layout.fragment_home) {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)
        binding.rvUpcomingEvents.layoutManager = LinearLayoutManager(requireContext())
        binding.eventsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUpcomingEvents.isNestedScrollingEnabled = true
        binding.eventsRecyclerView.isNestedScrollingEnabled = true

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { state ->
                    val events = when (state) {
                        is ScreenState.Success -> state.data
                        is ScreenState.Error -> state.cachedData.orEmpty()
                        else -> emptyList()
                    }
                    binding.eventsRecyclerView.adapter = EventAdapter(events, onAuthorClick = { userId ->
                        findNavController().navigate(R.id.profileFragment, Bundle().apply {
                            putLong(com.example.impulse.ui.profile.ProfileFragment.ARG_PROFILE_USER_ID, userId)
                        })
                    })
                    binding.rvUpcomingEvents.adapter = UpcomingEventAdapter(viewModel.upcoming(events))
                    if (state is ScreenState.Error) Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
