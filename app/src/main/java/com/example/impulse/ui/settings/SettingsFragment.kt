package com.example.impulse.ui.settings

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.example.impulse.R
import com.example.impulse.data.remote.dto.ProfileRequestDto
import com.example.impulse.data.remote.upload.toAvatarUploadPart
import com.example.impulse.databinding.FragmentSettingsBinding
import com.example.impulse.domain.model.User
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.auth.AuthViewModel
import com.example.impulse.ui.images.loadImpulseImage
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext



class SettingsFragment : Fragment(R.layout.fragment_settings) {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SettingsViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()
    private var originalUser: User? = null
    private var editing = false
    private var dirty = false
    private var pendingAvatarUri: Uri? = null
    private var rendering = false
    private var saving = false
    private var preparingAvatar = false

    private val avatarPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pendingAvatarUri = uri
            Glide.with(this).load(uri).circleCrop().placeholder(R.drawable.ic_avatar_placeholder).into(binding.avatarImage)
            updateDirtyState()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)
        listOf(binding.firstNameInput, binding.lastNameInput, binding.profileDescription).forEach { input ->
            val hint = input.hint
            input.doAfterTextChanged { input.hint = if (input.text.isNullOrEmpty()) hint else "" }
        }
        setEditing(true)
        binding.btnLogout.setOnClickListener { authViewModel.logout() }
        binding.editSaveButton.setOnClickListener {
            if (dirty) saveChanges()
        }
        binding.cancelButton.setOnClickListener {
            originalUser?.let(::showUser)
            pendingAvatarUri = null
            setEditing(true)
        }
        binding.deleteProfileButton.setOnClickListener { confirmProfileDelete() }
        val openPicker = View.OnClickListener {
            avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.avatarContainer.setOnClickListener(openPicker)
        binding.editAvatarButton.setOnClickListener(openPicker)
//        listOf(binding.firstNameInput, binding.lastNameInput, binding.phoneInput, binding.profileDescription).forEach {
        listOf(binding.firstNameInput, binding.lastNameInput, binding.profileDescription).forEach {
            it.doAfterTextChanged { if (!rendering) updateDirtyState() }
        }
        viewModel.load()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.user.collect { state ->
                    when (state) {
                        is ScreenState.Success -> {
                            if (saving) {
                                saving = false
                                editing = false
                                dirty = false
                                originalUser = state.data
                                setEditing(false)
                                showUser(state.data)
                                Toast.makeText(requireContext(), "Изменения сохранены", Toast.LENGTH_SHORT).show()
                            } else if (originalUser == null) {
                                originalUser = state.data
                                showUser(state.data)
                            }
                            binding.editSaveButton.isEnabled = true
                        }
                        is ScreenState.Error -> {
                            saving = false
                            binding.editSaveButton.isEnabled = true
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                        ScreenState.Loading -> binding.editSaveButton.isEnabled = false
                        else -> Unit
                    }
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                authViewModel.state.collect { state ->
                    binding.btnLogout.isEnabled = state !is ScreenState.Loading
                    if (state is ScreenState.Error) Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun confirmProfileDelete() {
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setTitle("Вы уверены, что хотите удалить свой профиль?")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                Toast.makeText(requireContext(),
                    "Удаление профиля пока не поддерживается серверным API",
                    Toast.LENGTH_LONG).show()
            }
            .create()

        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#707A85"))
    }

    private fun showUser(user: User) {
        rendering = true
        binding.firstNameInput.setText(user.firstName)
        binding.lastNameInput.setText(user.lastName)
//        binding.phoneInput.setText(user.phoneNumber.orEmpty())
        binding.profileDescription.setText(user.description.orEmpty())
        pendingAvatarUri = null
        if (!user.avatarUrl.isNullOrBlank()) binding.avatarImage.loadImpulseImage(user.avatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
        else binding.avatarImage.setImageResource(R.drawable.ic_person_outline)
        rendering = false
        updateDirtyState()
    }

    private fun setEditing(value: Boolean) {
        editing = value
        listOf(binding.firstNameInput, binding.lastNameInput, binding.profileDescription).forEach {
            it.isEnabled = true
            it.setTextColor(requireContext().getColor(R.color.text_primary))
        }
//        binding.phoneInput.isEnabled = false
//        binding.passwordInput.isEnabled = false
        binding.avatarContainer.isClickable = true
        binding.editAvatarButton.isClickable = true
        binding.cancelButton.visibility = View.VISIBLE
        binding.editSaveButton.text = "Сохранить"
        updateDirtyState()
    }

    private fun updateDirtyState() {
        val user = originalUser ?: return
        dirty = binding.firstNameInput.text?.toString()?.trim() != user.firstName ||
            binding.lastNameInput.text?.toString()?.trim() != user.lastName ||
            binding.profileDescription.text?.toString()?.trim().orEmpty() != user.description.orEmpty() || pendingAvatarUri != null
        binding.editSaveButton.text = "Сохранить"
        binding.editSaveButton.isEnabled = originalUser != null && viewModel.user.value !is ScreenState.Loading
        binding.cancelButton.isEnabled = viewModel.user.value !is ScreenState.Loading
    }

    private fun saveChanges() {
        val user = originalUser ?: return
        if (saving || preparingAvatar) return
        val firstName = binding.firstNameInput.text?.toString()?.trim().orEmpty()
        val lastName = binding.lastNameInput.text?.toString()?.trim().orEmpty()
        if (firstName.isBlank() || lastName.isBlank()) {
            Toast.makeText(requireContext(), "Имя и фамилия не должны быть пустыми", Toast.LENGTH_LONG).show()
            return
        }
        val request = ProfileRequestDto(
            firstName,
            lastName,
            user.email,
            user.avatarUrl,
            binding.profileDescription.text?.toString()?.trim()
        )
        val uri = pendingAvatarUri
        if (uri == null) {
            saving = true
            viewModel.save(request, null)
            return
        }
        preparingAvatar = true
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { Result.success(context.toAvatarUploadPart(uri)) }
            } catch (error: Exception) {
                Result.failure(error)
            } finally {
                preparingAvatar = false
            }
            if (pendingAvatarUri != uri) return@launch
            result
                .onSuccess { avatar ->
                    saving = true
                    viewModel.save(request, avatar)
                }
                .onFailure {
                    Toast.makeText(requireContext(), it.message ?: "Не удалось прочитать изображение", Toast.LENGTH_LONG).show()
                }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
