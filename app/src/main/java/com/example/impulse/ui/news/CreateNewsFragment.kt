package com.example.impulse.ui.news

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.core.widget.doAfterTextChanged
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
import com.example.impulse.ui.images.loadImpulseImage
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class CreateNewsFragment : Fragment(R.layout.fragment_create_news) {
    private var _binding: FragmentCreateNewsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CreateNewsViewModel by viewModels()
    private var selectedImageUri: Uri? = null
    private val editId get() = arguments?.getLong("newsId", -1L)?.takeIf { it > 0L }
    private var editing = false
    private var originalTitle = ""
    private var originalContent = ""
    private var originalImage: String? = null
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
        binding.createNewsHeading.text = if (editId != null) "Редактирование новости" else "Создание новости"
        listOf(binding.etNewsTitle, binding.etNewsContent).forEach { input ->
            val hint = input.hint
            input.doAfterTextChanged { input.hint = if (input.text.isNullOrEmpty()) hint else "" }
        }
        if (editId != null) {
            originalTitle = arguments?.getString("newsTitle").orEmpty()
            originalContent = arguments?.getString("newsContent").orEmpty()
            originalImage = arguments?.getString("newsImageUrl")
            binding.etNewsTitle.setText(originalTitle)
            binding.etNewsContent.setText(originalContent)
            originalImage?.let { binding.newsPhoto.loadImpulseImage(it, R.drawable.news_placeholder); binding.newsPhoto.visibility = View.VISIBLE; binding.photoPlaceholder.visibility = View.GONE }
            setEditing(true)
            binding.btnDeleteNews.visibility = View.VISIBLE
        }
        binding.btnAddPhoto.setOnClickListener { imagePicker.launch(arrayOf("image/*")) }
        binding.btnClose.setOnClickListener { findNavController().popBackStack() }
        binding.btnCancel.setOnClickListener {
            binding.etNewsTitle.setText(originalTitle); binding.etNewsContent.setText(originalContent)
            selectedImageUri = null
            if (originalImage.isNullOrBlank()) { binding.newsPhoto.visibility = View.GONE; binding.photoPlaceholder.visibility = View.VISIBLE }
            else { binding.newsPhoto.loadImpulseImage(originalImage, R.drawable.news_placeholder); binding.newsPhoto.visibility = View.VISIBLE; binding.photoPlaceholder.visibility = View.GONE }
            findNavController().popBackStack()
        }
        binding.btnCreateNews.setOnClickListener { publishNews() }
        binding.btnDeleteNews.setOnClickListener { confirmDelete() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.createdNews.collect { state ->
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
                } }
                launch {
                    viewModel.updatedNews.collect { state ->
                        binding.btnCreateNews.isEnabled = state !is ScreenState.Loading
                        when (state) {
                            is ScreenState.Success -> { Toast.makeText(requireContext(), "Новость изменена", Toast.LENGTH_LONG).show(); findNavController().popBackStack() }
                            is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.deletedNews.collect { state ->
                        binding.btnDeleteNews.isEnabled = state !is ScreenState.Loading
                        when (state) {
                            is ScreenState.Success -> findNavController().popBackStack()
                            is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun confirmDelete() {
        val id = editId ?: return
////        MaterialAlertDialogBuilder(requireContext())
////            .setTitle("Вы уверены, что хотите удалить новость?")
////            .setNegativeButton("Отмена", null)
////            .setPositiveButton("Удалить") { _, _ -> viewModel.delete(id) }
////            .show()
//        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
//// .setView(content)
//            .setBackground(androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
//// .setNegativeButton(R.string.action_cancel, null)
//// .create()
//
//// MaterialAlertDialogBuilder(requireContext(), R.style.CustomAlertDialog)
//
//        dialog.setTitle("Вы уверены, что хотите удалить новость?")
//            .setNegativeButton("Отмена", null)
//            .setPositiveButton("Удалить") { _, _ -> viewModel.delete(id) }
//            .show()

        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setTitle("Вы уверены, что хотите удалить новость?")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ -> viewModel.delete(id) }
            .create()

        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#707A85"))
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
        val request = NewsRequestDto(title = title, content = content, imageUrl = originalImage)
        if (editId != null) viewModel.update(editId!!, request, coverFile) else viewModel.create(request, coverFile)
    }

    private fun setEditing(value: Boolean) {
        editing = value
        listOf(binding.etNewsTitle, binding.etNewsContent).forEach { it.isEnabled = editId == null || value; it.setTextColor(requireContext().getColor(if (editId == null || value) R.color.text_primary else R.color.color_gray)) }
        binding.btnAddPhoto.isClickable = true
        binding.btnCancel.visibility = View.VISIBLE
        if (editId != null) binding.btnCreateNews.text = "Сохранить"
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
