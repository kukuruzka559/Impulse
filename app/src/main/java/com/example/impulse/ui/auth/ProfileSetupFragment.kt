package com.example.impulse.ui.auth


import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.data.remote.dto.ProfileRequestDto
import com.example.impulse.databinding.FragmentProfileSetupBinding
import com.example.impulse.ui.ScreenState
import android.widget.Toast
import kotlinx.coroutines.launch

class ProfileSetupFragment : Fragment(R.layout.fragment_profile_setup) {

    private var _binding: FragmentProfileSetupBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentProfileSetupBinding.bind(view)

        binding.startButton.setOnClickListener {
            val user = viewModel.currentUser()
            if (user == null) {
                Toast.makeText(requireContext(), "Сессия регистрации не найдена. Войдите снова.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            viewModel.updateProfile(
                ProfileRequestDto(
                    firstName = user.firstName,
                    lastName = user.lastName,
                    email = user.email,
                    avatarUrl = user.avatarUrl,
                    description = binding.profileDescription.text?.toString()?.trim()
                )
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    binding.startButton.isEnabled = state !is ScreenState.Loading
                    when (state) {
                        is ScreenState.Success -> findNavController().navigate(
                            R.id.homeFragment,
                            null,
                            NavOptions.Builder().setPopUpTo(R.id.loginFragment, true).build()
                        )
                        is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        else -> Unit
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
