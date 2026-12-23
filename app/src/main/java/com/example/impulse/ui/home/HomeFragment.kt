package com.example.impulse.ui.home

import android.os.Bundle
import android.view.View
import android.widget.Toast
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.RadioGroup
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.ui.chat.ChatViewModel
import com.example.impulse.ui.news.NewsShareSheet
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.example.impulse.R
import com.example.impulse.databinding.FragmentHomeBinding
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.launch

import android.graphics.Color
import androidx.appcompat.app.AlertDialog


class HomeFragment : Fragment(R.layout.fragment_home) {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()
    private var searchQuery = ""
    private var sort = EventSort.DATE
    private var cityQuery = ""
    private var currentEvents = emptyList<com.example.impulse.domain.model.Event>()

    private enum class EventSort { DATE, POPULARITY }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)
        binding.rvUpcomingEvents.layoutManager = LinearLayoutManager(requireContext())
        binding.eventsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        searchQuery = savedInstanceState?.getString("eventSearchQuery").orEmpty()
        sort = savedInstanceState?.getString("eventSort")?.let { EventSort.valueOf(it) } ?: EventSort.DATE
        cityQuery = savedInstanceState?.getString("eventCityQuery").orEmpty()
        updateSortTitle()
        updateCityLabel()
        binding.btnSort.setOnClickListener { showSortOptions() }
        binding.btnFilter.setOnClickListener { showFilters() }
        binding.rvUpcomingEvents.isNestedScrollingEnabled = true
        binding.eventsRecyclerView.isNestedScrollingEnabled = true

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.events.collect { state ->
                        val events = when (state) {
                            is ScreenState.Success -> state.data
                            is ScreenState.Error -> state.cachedData.orEmpty()
                            else -> emptyList()
                        }
                        currentEvents = events
                        renderEvents()

                        binding.rvUpcomingEvents.adapter = UpcomingEventAdapter(viewModel.upcoming(events))
                        // Ошибка фонового обновления не мешает показу списка из Room.
                        // Не показываем её как тост, если у пользователя уже есть локальные мероприятия.
                        if (state is ScreenState.Error && state.cachedData.isNullOrEmpty()) {
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }

                    }
                }
                launch {
                    viewModel.calendarEventIds.collect { renderEvents() }
                }
                launch {
                    viewModel.joiningEventIds.collect { renderEvents() }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        if (_binding != null) renderEvents()
    }

    val currentSearchQuery: String get() = searchQuery

    private fun showSortOptions() {
        val content = dialogContent("Сортировка мероприятий", "Выбери порядок мероприятий")
        val options = RadioGroup(requireContext()).apply {
            orientation = RadioGroup.VERTICAL
            setPadding(0, dp(14), 0, dp(8))
        }
        val ids = listOf(View.generateViewId(), View.generateViewId())
        listOf("По дате: ближайшие", "По популярности").forEachIndexed { index, label ->
            options.addView(MaterialRadioButton(requireContext()).apply {
                id = ids[index]
                text = label
                textSize = 15f
                setTextColor(Color.parseColor("#464B52"))
                buttonTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#4792FF"))
                setPadding(dp(12), 0, dp(12), 0)
                layoutParams = RadioGroup.LayoutParams(-1, dp(52)).apply {
                    if (index > 0) topMargin = dp(4)
                }
                background = androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_option)
            })
        }
        options.check(ids[sort.ordinal])
        content.addView(options)
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setView(content)
            .setBackground(androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setNegativeButton("Отмена", null)
            .create()
        options.setOnCheckedChangeListener { _, checkedId ->
            sort = EventSort.entries[ids.indexOf(checkedId)]
            renderEvents()
            updateSortTitle()
            dialog.dismiss()
        }
        dialog.show()

    }

    private fun updateSortTitle() {
        binding.tvSortTitle.text = when (sort) {
            EventSort.DATE -> "По дате: ближайшие"
            EventSort.POPULARITY -> "По популярности"
        }
    }

    private fun updateCityLabel() {
        binding.tvCityFilter.text = cityQuery
        binding.tvCityFilter.visibility = if (cityQuery.isBlank()) View.GONE else View.VISIBLE
        binding.btnFilter.imageTintList = android.content.res.ColorStateList.valueOf(
            Color.parseColor(if (cityQuery.isBlank()) "#C0C5CC" else "#4792FF")
        )
    }

    private fun showFilters() {
        val content = dialogContent("Фильтры", "Укажи город и выбери дополнительные параметры")
        val cityLabel = TextView(requireContext()).apply {
            text = "Искать в городе"
            setTextColor(Color.parseColor("#464B52"))
            textSize = 14f
        }
        val cityInput = TextInputEditText(requireContext()).apply {
            setSingleLine(true)
            setText(cityQuery)
            setTextColor(Color.parseColor("#464B52"))
            textSize = 16f
            setPadding(dp(16), 0, dp(16), 0)
            background = null
        }
        content.addView(cityLabel)
        content.addView(TextInputLayout(requireContext()).apply {
            hint = null
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_FILLED
            setBoxBackgroundColor(Color.parseColor("#F3F8FF"))
            setBoxCornerRadii(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat())
            boxStrokeWidth = 0
            boxStrokeWidthFocused = 0
            addView(cityInput, LinearLayout.LayoutParams(-1, dp(56)))
        }, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(6) })
        val check = android.widget.CheckBox(requireContext()).apply {
            text = "Показывать прошедшие мероприятия"
            isChecked = viewModel.showPastEvents.value
            setPadding(0, dp(12), 0, dp(12))
        }
        content.addView(check)
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setView(content)
            .setBackground(androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Применить") { _, _ ->
                viewModel.setShowPastEvents(check.isChecked)
                cityQuery = cityInput.text.toString().trim()
                updateCityLabel()
                renderEvents()
            }.show()

        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            .setTextColor(Color.parseColor("#707A85"))
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            .setTextColor(Color.parseColor("#4792FF"))






    }

    private fun dialogContent(title: String, subtitle: String): LinearLayout = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(22), dp(22), dp(8))
        addView(TextView(requireContext()).apply {
            text = title
            setTextColor(Color.parseColor("#464B52"))
            textSize = 20f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        addView(TextView(requireContext()).apply {
            text = subtitle
            setTextColor(Color.parseColor("#707A85"))
            textSize = 14f
            setPadding(0, dp(5), 0, 0)
        })
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun renderEvents() {
        val now = System.currentTimeMillis()
        val query = searchQuery.trim()
        val city = cityQuery.trim()
        val filtered = currentEvents.filter { event ->
            (viewModel.showPastEvents.value || event.startAtMillis >= now) &&
                (city.isBlank() || event.location.contains(city, ignoreCase = true)) &&
                (query.isBlank() || event.title.contains(query, true) || event.description.contains(query, true))
        }
        val sorted = when (sort) {
            EventSort.DATE -> filtered.sortedBy { it.startAtMillis }
            EventSort.POPULARITY -> filtered.sortedWith(compareByDescending<com.example.impulse.domain.model.Event> { it.participantsCount }.thenBy { it.startAtMillis })
        }
        binding.eventsRecyclerView.adapter = EventAdapter(sorted, onAuthorClick = { userId ->
            findNavController().navigate(R.id.profileFragment, Bundle().apply {
                putLong(com.example.impulse.ui.profile.ProfileFragment.ARG_PROFILE_USER_ID, userId)
            })
        }, onAddToCalendar = ::addEventToCalendar, onShowOnMap = ::showEventOnMap, onShare = ::shareEvent,
            calendarEventIds = calendarEventIds(),
            pendingCalendarIds = viewModel.joiningEventIds.value)
    }

    private fun calendarEventIds(): Set<Long> {
        val userId = viewModel.currentUserId
        return viewModel.calendarEventIds.value + currentEvents
            .asSequence()
            .filter { it.authorId == userId }
            .map { it.id }
            .toSet()
    }

    private fun addEventToCalendar(event: com.example.impulse.domain.model.Event) {
        if (event.id in calendarEventIds() || event.id in viewModel.joiningEventIds.value) return
        if (event.authorId == viewModel.currentUserId) {
            Toast.makeText(requireContext(), R.string.event_own_join_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        viewModel.markJoining(event.id)
        viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching { viewModel.joinEvent(event.id) }
            if (result.isSuccess) viewModel.markInCalendar(event.id)
            viewModel.clearJoining(event.id)
            if (!isAdded) return@launch
            val message = if (result.isSuccess) R.string.event_joined else R.string.event_join_failed
            Toast.makeText(requireContext(), result.exceptionOrNull()?.message ?: getString(message), Toast.LENGTH_LONG).show()
            if (result.isSuccess) viewModel.refresh()
        }
    }

    private fun showEventOnMap(event: com.example.impulse.domain.model.Event) {
        val latitude = event.latitude
        val longitude = event.longitude
        if (latitude == null || longitude == null) {
            Toast.makeText(requireContext(), R.string.event_no_coordinates, Toast.LENGTH_SHORT).show()
            return
        }
        findNavController().navigate(R.id.mapFragment, Bundle().apply {
            putLong(com.example.impulse.ui.map.MapFragment.ARG_EVENT_ID, event.id)
        })
    }

    private fun shareEvent(event: com.example.impulse.domain.model.Event) {
        NewsShareSheet(this, chatViewModel, binding.root).show(event)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("eventSearchQuery", searchQuery)
        outState.putString("eventSort", sort.name)
        outState.putString("eventCityQuery", cityQuery)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
