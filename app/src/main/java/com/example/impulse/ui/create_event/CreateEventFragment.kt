
package com.example.impulse.ui.create_event

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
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
import com.example.impulse.R
import com.example.impulse.data.remote.dto.EventRequestDto
import com.example.impulse.data.remote.upload.toUploadPart
import com.example.impulse.databinding.FragmentCreateEventBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.time.Instant
import kotlinx.coroutines.launch

class CreateEventFragment : Fragment(R.layout.fragment_create_event) {

    private var _binding: FragmentCreateEventBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CreateEventViewModel by viewModels()

    private var selectedDate = Calendar.getInstance()

    private var startHour = 11
    private var startMinute = 0

    private var endHour = 12
    private var endMinute = 0

    private var selectedImageUri: Uri? = null
    private val editId get() = arguments?.getLong("eventId", -1L)?.takeIf { it > 0L }
    private var editing = false
    private var originalImage: String? = null

    private val imagePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {
            try {
                requireContext().contentResolver
                    .takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
            } catch (_: SecurityException) {
                // Временный доступ к изображению уже может быть предоставлен.
            }

            selectedImageUri = uri

            binding.ivEventPhoto.setImageURI(uri)
            binding.ivEventPhoto.visibility = View.VISIBLE
            binding.layoutPhotoPlaceholder.visibility = View.GONE
        }
    }

    private val visibilityOptions = listOf(
        "Личный календарь",
        "Для всех",
        "Для подписчиков и друзей",
        "Только для друзей"
    )

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentCreateEventBinding.bind(view)
        binding.createEventHeading.text = if (editId != null) "Редактирование мероприятия" else "Создание мероприятия"

        listOf(binding.etEventDescription, binding.etEventLocation).forEach { input ->
            val hint = input.hint
            input.doAfterTextChanged { input.hint = if (input.text.isNullOrEmpty()) hint else "" }
        }

        setupVisibilityDropdown()
        setupDatePicker()
        setupTimePickers()
        setupImagePicker()
        setupButtons()

        if (editId != null) {
            binding.etEventTitle.setText(arguments?.getString("eventTitle"))
            binding.etEventDescription.setText(arguments?.getString("eventDescription"))
            binding.etEventLocation.setText(arguments?.getString("eventLocation"))
            val start = arguments?.getLong("eventStart", 0L) ?: 0L
            val end = arguments?.getLong("eventEnd", start) ?: start
            selectedDate.timeInMillis = start
            val startCalendar = Calendar.getInstance().apply { timeInMillis = start }
            val endCalendar = Calendar.getInstance().apply { timeInMillis = end }
            startHour = startCalendar.get(Calendar.HOUR_OF_DAY); startMinute = startCalendar.get(Calendar.MINUTE)
            endHour = endCalendar.get(Calendar.HOUR_OF_DAY); endMinute = endCalendar.get(Calendar.MINUTE)
            originalImage = arguments?.getString("eventImageUrl")
            val visibility = arguments?.getString("eventVisibility").orEmpty()
        binding.actvVisibility.setText(when (visibility) { "PRIVATE" -> visibilityOptions[0]; "PUBLIC" -> visibilityOptions[1]; "FOLLOWERS_AND_FRIENDS" -> visibilityOptions[2]; "FRIENDS_ONLY" -> visibilityOptions[3]; else -> visibilityOptions[0] }, false)
            originalImage?.let { binding.ivEventPhoto.loadImpulseImage(it, R.drawable.event_placeholder); binding.ivEventPhoto.visibility = View.VISIBLE; binding.layoutPhotoPlaceholder.visibility = View.GONE }
            setEditing(true)
            binding.btnDeleteEvent.visibility = View.VISIBLE
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.createdEvent.collect { state ->
                    binding.btnCreateEvent.isEnabled = state !is ScreenState.Loading
                    when (state) {
                        is ScreenState.Success -> {
                            val message = state.data.coverUploadError?.let {
                                "Мероприятие создано, но не удалось загрузить обложку: $it"
                            } ?: "Мероприятие создано"
                            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                            findNavController().popBackStack()
                        }
                        is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        else -> Unit
                    }
                } }
                launch {
                    viewModel.updatedEvent.collect { state ->
                        binding.btnCreateEvent.isEnabled = state !is ScreenState.Loading
                        when (state) {
                            is ScreenState.Success -> { Toast.makeText(requireContext(), "Мероприятие изменено", Toast.LENGTH_LONG).show(); findNavController().popBackStack() }
                            is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.deletedEvent.collect { state ->
                        binding.btnDeleteEvent.isEnabled = state !is ScreenState.Loading
                        when (state) {
                            is ScreenState.Success -> findNavController().popBackStack()
                            is ScreenState.Error -> Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            else -> Unit
                        }
                    }
                }
            }
        }

        updateDateText()
        updateStartTimeText()
        updateEndTimeText()
    }

    private fun setupVisibilityDropdown() {
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_list_item_1,
            visibilityOptions
        )

        binding.actvVisibility.setAdapter(adapter)
        binding.actvVisibility.setText(
            visibilityOptions[0],
            false
        )
    }

    private fun setupDatePicker() {
        binding.etEventDate.setOnClickListener {
            showDatePicker()
        }
    }

    private fun showDatePicker() {

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Выберите дату")
            .setSelection(toUtcDate(selectedDate))
            .build()

        picker.addOnPositiveButtonClickListener { selection ->

            val utcCalendar = Calendar.getInstance(
                TimeZone.getTimeZone("UTC")
            ).apply {
                timeInMillis = selection
            }

            selectedDate.set(
                utcCalendar.get(Calendar.YEAR),
                utcCalendar.get(Calendar.MONTH),
                utcCalendar.get(Calendar.DAY_OF_MONTH)
            )

            updateDateText()
        }

        picker.show(
            parentFragmentManager,
            "EVENT_DATE_PICKER"
        )
    }

    // MaterialDatePicker использует UTC для календарной даты
    private fun toUtcDate(calendar: Calendar): Long {
        return Calendar.getInstance(
            TimeZone.getTimeZone("UTC")
        ).apply {
            clear()
            set(
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
    }

    private fun setupTimePickers() {

        binding.etStartTime.setOnClickListener {
            showTimePicker(
                initialHour = startHour,
                initialMinute = startMinute
            ) { hour, minute ->

                startHour = hour
                startMinute = minute

                updateStartTimeText()

                if (endHour * 60 + endMinute <=
                    startHour * 60 + startMinute
                ) {
                    endHour = (startHour + 1) % 24
                    endMinute = startMinute
                    updateEndTimeText()
                }
            }
        }

        binding.etEndTime.setOnClickListener {
            showTimePicker(
                initialHour = endHour,
                initialMinute = endMinute
            ) { hour, minute ->

                endHour = hour
                endMinute = minute

                updateEndTimeText()
            }
        }
    }

    private fun showTimePicker(
        initialHour: Int,
        initialMinute: Int,
        onSelected: (Int, Int) -> Unit
    ) {
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(initialHour)
            .setMinute(initialMinute)
            .setTitleText("Выберите время")
            .build()

        picker.addOnPositiveButtonClickListener {
            onSelected(
                picker.hour,
                picker.minute
            )
        }

        picker.show(
            parentFragmentManager,
            "EVENT_TIME_PICKER"
        )
    }

    private fun setupImagePicker() {
        binding.btnAddPhoto.setOnClickListener {
            imagePicker.launch(arrayOf("image/*"))
        }
    }

    private fun setupButtons() {

        binding.btnClose.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnCancel.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnCreateEvent.setOnClickListener {
            createEvent()
        }
        binding.btnDeleteEvent.setOnClickListener { confirmDelete() }
    }

    private fun confirmDelete() {
        val id = editId ?: return

//        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
////            .setView(content)
//            .setBackground(androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
////            .setNegativeButton(R.string.action_cancel, null)
////            .create()
//
////        MaterialAlertDialogBuilder(requireContext(), R.style.CustomAlertDialog)
//
//        dialog.setTitle("Вы уверены, что хотите удалить мероприятие?")
//            .setNegativeButton("Отмена", null)
//            .setPositiveButton("Удалить") { _, _ -> viewModel.delete(id) }
//            .show()
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setTitle("Вы уверены, что хотите удалить мероприятие?")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ -> viewModel.delete(id) }
            .create()

        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#707A85"))
    }

    private fun updateDateText() {
        val formatter = SimpleDateFormat(
            "d MMMM, yyyy",
            Locale("ru")
        )

        binding.etEventDate.setText(
            formatter.format(selectedDate.time)
        )
    }

    private fun updateStartTimeText() {
        binding.etStartTime.setText(
            String.format(
                Locale.getDefault(),
                "%02d:%02d",
                startHour,
                startMinute
            )
        )
    }

    private fun updateEndTimeText() {
        binding.etEndTime.setText(
            String.format(
                Locale.getDefault(),
                "%02d:%02d",
                endHour,
                endMinute
            )
        )
    }

    private fun createEvent() {

        val title = binding.etEventTitle.text
            ?.toString()?.trim().orEmpty()

        val description = binding.etEventDescription.text
            ?.toString()?.trim().orEmpty()

        val location = binding.etEventLocation.text
            ?.toString()?.trim().orEmpty()

        val visibility = binding.actvVisibility.text
            ?.toString().orEmpty()

        if (title.isBlank()) {
            binding.etEventTitle.error = "Введите название"
            return
        }

        if (visibility !in visibilityOptions) {
            binding.actvVisibility.error = "Выберите видимость"
            return
        }

        val start = (selectedDate.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val end = (selectedDate.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, endHour)
            set(Calendar.MINUTE, endMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (end.timeInMillis <= start.timeInMillis) {
            binding.etEndTime.error =
                "Время окончания должно быть позже начала"
            return
        }

        val visibilityCode = when (visibility) {
            "Личный календарь" -> "PRIVATE"
            "Для всех" -> "PUBLIC"
            "Для подписчиков и друзей" -> "FOLLOWERS_AND_FRIENDS"
            "Только для друзей" -> "FRIENDS_ONLY"
            else -> return
        }

        val coverFile = try { selectedImageUri?.let { requireContext().toUploadPart(it) } } catch (error: Exception) { Toast.makeText(requireContext(), error.message ?: "Не удалось прочитать изображение", Toast.LENGTH_LONG).show(); return }
        binding.btnCreateEvent.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            val coordinates = try {
                viewModel.coordinatesFor(location)
            } catch (error: Exception) {
                binding.btnCreateEvent.isEnabled = true
                Toast.makeText(requireContext(), error.message ?: "Не удалось определить координаты адреса", Toast.LENGTH_LONG).show()
                return@launch
            }
            val request = EventRequestDto(
                title = title,
                description = description,
                startDateTime = Instant.ofEpochMilli(start.timeInMillis).toString(),
                endDateTime = Instant.ofEpochMilli(end.timeInMillis).toString(),
                address = location.ifBlank { null },
                latitude = coordinates?.first,
                longitude = coordinates?.second,
                imageUrl = originalImage,
                visibility = visibilityCode
            )
            if (editId != null) viewModel.update(editId!!, request, coverFile) else viewModel.create(request, coverFile)
        }
    }

    private fun restoreEvent() {
        binding.etEventTitle.setText(arguments?.getString("eventTitle")); binding.etEventDescription.setText(arguments?.getString("eventDescription")); binding.etEventLocation.setText(arguments?.getString("eventLocation"))
        selectedDate.timeInMillis = arguments?.getLong("eventStart", selectedDate.timeInMillis) ?: selectedDate.timeInMillis
        val s = Calendar.getInstance().apply { timeInMillis = selectedDate.timeInMillis }
        val e = Calendar.getInstance().apply { timeInMillis = arguments?.getLong("eventEnd", selectedDate.timeInMillis) ?: selectedDate.timeInMillis }
        startHour = s.get(Calendar.HOUR_OF_DAY); startMinute = s.get(Calendar.MINUTE); endHour = e.get(Calendar.HOUR_OF_DAY); endMinute = e.get(Calendar.MINUTE)
        val visibility = arguments?.getString("eventVisibility").orEmpty()
        binding.actvVisibility.setText(when (visibility) { "PRIVATE" -> visibilityOptions[0]; "PUBLIC" -> visibilityOptions[1]; "FOLLOWERS_AND_FRIENDS" -> visibilityOptions[2]; "FRIENDS_ONLY" -> visibilityOptions[3]; else -> visibilityOptions[0] }, false)
        originalImage?.let { binding.ivEventPhoto.loadImpulseImage(it, R.drawable.event_placeholder); binding.ivEventPhoto.visibility = View.VISIBLE; binding.layoutPhotoPlaceholder.visibility = View.GONE } ?: run { binding.ivEventPhoto.visibility = View.GONE; binding.layoutPhotoPlaceholder.visibility = View.VISIBLE }
        updateDateText(); updateStartTimeText(); updateEndTimeText()
    }

    private fun setEditing(value: Boolean) {
        editing = value
        val enabled = editId == null || value
        listOf(binding.etEventTitle, binding.etEventDescription, binding.etEventLocation, binding.actvVisibility, binding.etEventDate, binding.etStartTime, binding.etEndTime).forEach { field ->
            field.isEnabled = enabled
            (field as? android.widget.TextView)?.setTextColor(requireContext().getColor(if (enabled) R.color.text_primary else R.color.color_gray))
        }
        binding.btnAddPhoto.isClickable = enabled
        binding.btnCancel.visibility = View.VISIBLE
        if (editId != null) binding.btnCreateEvent.text = "Сохранить"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

internal fun eventVisibilityCode(option: String): String =
    if (option == "Личный календарь") "PRIVATE" else "PUBLIC"
