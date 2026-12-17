package com.example.impulse.ui.news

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
import com.example.impulse.data.remote.dto.NewsRequestDto
import com.example.impulse.data.remote.upload.toUploadPart
import com.example.impulse.databinding.FragmentCreateNewsBinding
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.launch

class CreateNewsFragment : Fragment(R.layout.fragment_create_news) {
    private var _binding: FragmentCreateNewsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CreateNewsViewModel by viewModels()
    private var selectedImageUri: Uri? = null
    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                requireContext().contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Temporary read access remains valid for this screen.
            }
            selectedImageUri = uri
            Glide.with(this).load(uri).centerCrop().into(binding.newsPhoto)
            binding.newsPhoto.visibility = View.VISIBLE
            binding.photoPlaceholder.visibility = View.GONE
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentCreateNewsBinding.bind(view)
        binding.btnAddPhoto.setOnClickListener { imagePicker.launch(arrayOf("image/*")) }
        binding.btnClose.setOnClickListener { findNavController().popBackStack() }
        binding.btnCancel.setOnClickListener { findNavController().popBackStack() }
        binding.btnCreateNews.setOnClickListener { publishNews() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.createdNews.collect { state ->
                    binding.btnCreateNews.isEnabled = state !is ScreenState.Loading
                    when (state) {
                        is ScreenState.Success -> {
                            val message = state.data.coverUploadError?.let {
                                "Новость опубликована, но обложка не загрузилась: $it"
                            } ?: "Новость опубликована"
                            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                            findNavController().popBackStack()
                        }
                        is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun publishNews() {
        val title = binding.etNewsTitle.text?.toString()?.trim().orEmpty()
        val content = binding.etNewsContent.text?.toString()?.trim().orEmpty()
        if (title.isBlank()) {
            binding.etNewsTitle.error = "Введите заголовок"
            return
        }
        if (content.isBlank()) {
            binding.etNewsContent.error = "Введите текст новости"
            return
        }
        val coverFile = try {
            selectedImageUri?.let { requireContext().toUploadPart(it) }
        } catch (error: Exception) {
            Toast.makeText(requireContext(), error.message ?: "Не удалось прочитать изображение", Toast.LENGTH_LONG).show()
            return
        }
        viewModel.create(NewsRequestDto(title = title, content = content), coverFile)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
