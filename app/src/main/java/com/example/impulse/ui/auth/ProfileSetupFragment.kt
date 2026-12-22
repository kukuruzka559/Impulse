package com.example.impulse.ui.auth

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.example.impulse.R
import com.example.impulse.data.remote.upload.toUploadPart
import com.example.impulse.data.remote.dto.ProfileRequestDto
import com.example.impulse.databinding.FragmentProfileSetupBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import kotlinx.coroutines.launch

class ProfileSetupFragment : Fragment(R.layout.fragment_profile_setup) {

    private var _binding: FragmentProfileSetupBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()
    private val avatarPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                requireContext().contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Provider returned temporary read access.
            }
            Glide.with(this).load(uri).circleCrop().placeholder(R.drawable.ic_avatar_placeholder).into(binding.avatarImage)
            runCatching { requireContext().toUploadPart(uri) }
                .onSuccess(viewModel::uploadAvatar)
                .onFailure { Toast.makeText(requireContext(), it.message ?: "Не удалось прочитать изображение", Toast.LENGTH_LONG).show() }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentProfileSetupBinding.bind(view)

        val firstName = viewModel.currentUser()?.firstName?.trim().orEmpty()
        binding.greeting.text = if (firstName.isNotEmpty()) "Здравствуй, $firstName" else "Здравствуй!"

        val openAvatarPicker = View.OnClickListener { avatarPicker.launch(arrayOf("image/*")) }
        binding.avatarContainer.setOnClickListener(openAvatarPicker)
        binding.editAvatarButton.setOnClickListener(openAvatarPicker)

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
                    binding.startButton.isEnabled = state !is ScreenState.Loading && viewModel.avatarState.value !is ScreenState.Loading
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
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.avatarState.collect { state ->
                    binding.startButton.isEnabled = state !is ScreenState.Loading && viewModel.state.value !is ScreenState.Loading
                    when (state) {
                        is ScreenState.Success -> {
                            val url = state.data.avatarUrl
                            if (!url.isNullOrBlank()) binding.avatarImage.loadImpulseImage(url, R.drawable.ic_avatar_placeholder, circleCrop = true)
                        }
                        is ScreenState.Error -> {
                            val savedAvatar = viewModel.currentUser()?.avatarUrl
                            if (!savedAvatar.isNullOrBlank()) {
                                binding.avatarImage.loadImpulseImage(savedAvatar, R.drawable.ic_avatar_placeholder, circleCrop = true)
                            } else {
                                binding.avatarImage.setImageResource(R.drawable.ic_person_outline)
                            }
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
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
