package com.example.impulse.ui.chat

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
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.example.impulse.R
import com.example.impulse.data.remote.upload.toUploadPart
import com.example.impulse.databinding.FragmentCreateGroupDetailsBinding
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.launch

class CreateGroupDetailsFragment :
    Fragment(R.layout.fragment_create_group_details) {

    private val viewModel: ChatViewModel by viewModels()

    private var _binding: FragmentCreateGroupDetailsBinding? = null
    private val binding get() = _binding!!

    private var selectedNames = arrayListOf<String>()
    private var selectedIds = longArrayOf()
    private var selectedImageUri: Uri? = null

    private val groupImagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                requireContext().contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Provider returned temporary read access.
            }
            selectedImageUri = uri
            showSelectedImage(uri)
        }
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentCreateGroupDetailsBinding.bind(view)
        selectedImageUri = savedInstanceState?.getString(STATE_GROUP_IMAGE_URI)?.let(Uri::parse)
        selectedImageUri?.let(::showSelectedImage)

        selectedNames =
            arguments?.getStringArrayList("selectedContactNames")
                ?: arrayListOf()
        selectedIds = arguments?.getLongArray("selectedContactIds") ?: longArrayOf()

        binding.selectedMembers.text =
            "Участников: ${selectedNames.size}"

        binding.backButton.setOnClickListener {
            findNavController().popBackStack()
        }

        val openGroupImagePicker = View.OnClickListener { groupImagePicker.launch(arrayOf("image/*")) }
        binding.groupImageContainer.setOnClickListener(openGroupImagePicker)
        binding.editGroupImageButton.setOnClickListener(openGroupImagePicker)

        binding.cancelButton.setOnClickListener {
            findNavController().popBackStack(
                R.id.chatFragment,
                false
            )
        }

        binding.createButton.setOnClickListener {

            val title = binding.groupNameInput.text
                .toString()
                .trim()

            val description = binding.groupDescriptionInput.text
                .toString()
                .trim()

            if (title.isBlank()) {
                binding.groupNameInput.error = "Введите название"
                return@setOnClickListener
            }

            val groupImage = try {
                selectedImageUri?.let { requireContext().toUploadPart(it) }
            } catch (error: Exception) {
                Toast.makeText(requireContext(), error.message ?: "Не удалось прочитать изображение", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            binding.createButton.isEnabled = false
            viewModel.createGroup(title, description, selectedIds.toList(), groupImage)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.createdGroup.collect { state ->
                    when (state) {
                        is ScreenState.Success -> {
                            state.data.imageUploadError?.let { error ->
                                Toast.makeText(
                                    requireContext(),
                                    "Группа создана, но изображение не загрузилось: $error",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            findNavController().popBackStack(R.id.chatFragment, false)
                        }
                        is ScreenState.Error -> {
                            binding.createButton.isEnabled = true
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

    override fun onSaveInstanceState(outState: Bundle) {
        selectedImageUri?.let { outState.putString(STATE_GROUP_IMAGE_URI, it.toString()) }
        super.onSaveInstanceState(outState)
    }

    private fun showSelectedImage(uri: Uri) {
        val imageView = _binding?.groupImage ?: return
        Glide.with(this)
            .load(uri)
            .circleCrop()
            .placeholder(R.drawable.ic_users)
            .into(imageView)
    }

    private companion object {
        const val STATE_GROUP_IMAGE_URI = "state_group_image_uri"
    }
}
