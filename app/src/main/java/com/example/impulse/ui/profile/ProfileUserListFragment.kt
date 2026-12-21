package com.example.impulse.ui.profile

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.databinding.FragmentUserListBinding
import com.example.impulse.domain.model.User
import com.example.impulse.EventsApplication
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.launch

class ProfileUserListFragment : Fragment(R.layout.fragment_user_list) {
    private var _binding: FragmentUserListBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ProfileUserListAdapter
    private val pending = mutableSetOf<Long>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentUserListBinding.bind(view)
        val ownerId = requireArguments().getLong(ARG_OWNER_ID)
        val following = requireArguments().getBoolean(ARG_FOLLOWING)
        val showUnfollow = requireArguments().getBoolean(ARG_SHOW_UNFOLLOW)
        binding.tvListTitle.text = if (following) "Подписки" else "Подписчики"
        adapter = ProfileUserListAdapter(showUnfollow, ::openProfile, ::unfollow)
        binding.rvUsers.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUsers.adapter = adapter
        viewLifecycleOwner.lifecycleScope.launch {
            val repo = (requireActivity().application as EventsApplication).container.userRepository
            runCatching { if (following) repo.getFollowing(ownerId) else repo.getFollowers(ownerId) }
                .onSuccess { if (_binding != null) adapter.submit(it) }
                .onFailure { if (_binding != null) Toast.makeText(requireContext(), it.message ?: "Не удалось загрузить список", Toast.LENGTH_LONG).show() }
        }
    }

    private fun openProfile(id: Long) {
        findNavController().navigate(R.id.profileFragment, Bundle().apply { putLong(ProfileFragment.ARG_PROFILE_USER_ID, id) })
    }

    private fun unfollow(user: User) {
        if (!pending.add(user.id)) return
        adapter.setPending(user.id, true)
        viewLifecycleOwner.lifecycleScope.launch {
            val repo = (requireActivity().application as EventsApplication).container.userRepository
            runCatching { repo.unfollow(user.id) }
                .onSuccess { adapter.remove(user.id) }
                .onFailure { Toast.makeText(requireContext(), it.message ?: "Не удалось отписаться", Toast.LENGTH_LONG).show() }
            pending.remove(user.id)
            if (_binding != null) adapter.setPending(user.id, false)
        }
    }

    override fun onDestroyView() { _binding = null; super.onDestroyView() }

    companion object {
        const val ARG_OWNER_ID = "ownerId"
        const val ARG_FOLLOWING = "following"
        const val ARG_SHOW_UNFOLLOW = "showUnfollow"
    }
}
