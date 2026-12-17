
package com.example.impulse.ui.create_event

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.impulse.R
import com.example.impulse.data.remote.dto.EventRequestDto
import com.example.impulse.data.remote.upload.toUploadPart
import com.example.impulse.databinding.FragmentCreateEventBinding
import com.example.impulse.ui.ScreenState
import com.google.android.material.datepicker.MaterialDatePicker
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

        setupVisibilityDropdown()
        setupDatePicker()
        setupTimePickers()
        setupImagePicker()
        setupButtons()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.createdEvent.collect { state ->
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

        val coverFile = selectedImageUri?.let { requireContext().toUploadPart(it) }
        viewModel.create(
            EventRequestDto(
                title = title,
                description = description,
                startDateTime = Instant.ofEpochMilli(start.timeInMillis).toString(),
                endDateTime = Instant.ofEpochMilli(end.timeInMillis).toString(),
                address = location.ifBlank { null },
                imageUrl = null,
                visibility = visibilityCode
            ),
            coverFile
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
