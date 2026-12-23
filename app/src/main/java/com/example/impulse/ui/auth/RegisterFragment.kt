package com.example.impulse.ui.auth

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ImageButton
import android.widget.Toast
import com.google.android.material.textfield.TextInputEditText
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.databinding.FragmentRegisterBinding
import com.example.impulse.data.remote.dto.RegisterRequestDto
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.launch

class RegisterFragment : Fragment(R.layout.fragment_register) {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentRegisterBinding.bind(view)

        setupPasswordVisibilityToggle(binding.passwordInput, binding.btnPasswordVisibility)
        setupPasswordVisibilityToggle(binding.repeatPasswordInput, binding.btnRepeatPasswordVisibility)

        binding.registerButton.setOnClickListener {
            val firstName = binding.firstNameInput.text?.toString()?.trim().orEmpty()
            val lastName = binding.lastNameInput.text?.toString()?.trim().orEmpty()
            val phone = binding.phoneInput.text?.toString()?.trim().orEmpty()
            val password = binding.passwordInput.text?.toString().orEmpty()
            val repeated = binding.repeatPasswordInput.text?.toString().orEmpty()

            if (firstName.isBlank()) {
                binding.firstNameInput.error = "Введите имя"
                return@setOnClickListener
            }
            if (lastName.isBlank()) {
                binding.lastNameInput.error = "Введите фамилию"
                return@setOnClickListener
            }
            if (!Regex("^\\+?[0-9]{7,15}$").matches(phone)) {
                binding.phoneInput.error = "Введите корректный номер телефона"
                return@setOnClickListener
            }
            if (password.length < 8) {
                binding.passwordInput.error = "Пароль должен содержать не менее 8 символов"
                return@setOnClickListener
            }
            if (password != repeated) {
                binding.repeatPasswordInput.error = "Пароли не совпадают"
                return@setOnClickListener
            }

            viewModel.register(
                RegisterRequestDto(
                    firstName = firstName,
                    lastName = lastName,
                    phone = phone,
                    password = password
                )
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    binding.registerButton.isEnabled = state !is ScreenState.Loading
                    when (state) {
                        is ScreenState.Success -> findNavController().navigate(
                            R.id.profileSetupFragment,
                            null,
                            androidx.navigation.NavOptions.Builder().setPopUpTo(R.id.registerFragment, true).build()
                        )
                        is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        else -> Unit
                    }
                }
            }
        }

        binding.goToLoginButton.setOnClickListener {
            findNavController().navigate(R.id.loginFragment)
        }
    }

    private fun setupPasswordVisibilityToggle(input: TextInputEditText, toggle: ImageButton) {
        toggle.setOnClickListener {
            val isVisible = input.inputType and InputType.TYPE_MASK_VARIATION ==
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            input.inputType = if (isVisible) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            }
            input.setSelection(input.text?.length ?: 0)
            toggle.setImageResource(if (isVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off)
            toggle.contentDescription = if (isVisible) "Показать пароль" else "Скрыть пароль"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
