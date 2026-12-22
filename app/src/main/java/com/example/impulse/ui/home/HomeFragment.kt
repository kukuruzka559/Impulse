package com.example.impulse.ui.home

import android.os.Bundle
import android.view.View
import android.widget.Toast
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.example.impulse.R
import com.example.impulse.databinding.FragmentHomeBinding
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.launch

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import androidx.appcompat.app.AlertDialog


class HomeFragment : Fragment(R.layout.fragment_home) {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()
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
        updateSortTitle()
        binding.btnSort.setOnClickListener { showSortOptions() }
        binding.btnFilter.setOnClickListener { showFilters() }
        binding.rvUpcomingEvents.isNestedScrollingEnabled = true
        binding.eventsRecyclerView.isNestedScrollingEnabled = true

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { state ->
                    val events = when (state) {
                        is ScreenState.Success -> state.data
                        is ScreenState.Error -> state.cachedData.orEmpty()
                        else -> emptyList()
                    }
                    currentEvents = events
                    renderEvents()

                    binding.rvUpcomingEvents.adapter = UpcomingEventAdapter(viewModel.upcoming(events))
                    if (state is ScreenState.Error) Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()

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

//        val context = ContextThemeWrapper(requireContext(), R.style.CustomAlertDialog)

        val options = arrayOf("По дате: ближайшие", "По популярности")

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Сортировка")
            .setSingleChoiceItems(options, sort.ordinal) { dialog, index ->
                sort = EventSort.entries[index]
                renderEvents()
                updateSortTitle()
                dialog.dismiss()
            }.setNegativeButton("Отмена", null).show()

//        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
//            .setTextColor(Color.parseColor("#FF5252"))
        val background = GradientDrawable().apply{ setColor(Color.WHITE)
            cornerRadius = 40f }
        dialog.window?.setBackgroundDrawable(background)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            .setTextColor(Color.parseColor("#707A85"))


    }

    private fun updateSortTitle() {
        binding.tvSortTitle.text = when (sort) {
            EventSort.DATE -> "По дате: ближайшие"
            EventSort.POPULARITY -> "По популярности"
        }
    }

    private fun showFilters() {
        val density = resources.displayMetrics.density
        val content = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * density).toInt(), (8 * density).toInt(), (24 * density).toInt(), 0)
        }
        val cityLabel = TextView(requireContext()).apply {
            text = "Искать в городе"
            setTextColor(Color.parseColor("#464B52"))
            textSize = 14f
        }
        val cityInput = EditText(requireContext()).apply {
            setSingleLine(true)
            setText(cityQuery)
            // No hint: the label above names this field.
            setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
        }
        content.addView(cityLabel)
        content.addView(cityInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        val check = android.widget.CheckBox(requireContext()).apply {
            text = "Показывать прошедшие мероприятия"
            isChecked = viewModel.showPastEvents.value
            setPadding(0, (12 * density).toInt(), 0, (12 * density).toInt())
        }
        content.addView(check)
        val dialog = MaterialAlertDialogBuilder(requireContext()).setTitle("Фильтры").setView(content)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Применить") { _, _ ->
                viewModel.setShowPastEvents(check.isChecked)
                cityQuery = cityInput.text.toString().trim()
                renderEvents()
            }.show()

        val background = GradientDrawable().apply{ setColor(Color.WHITE)
            cornerRadius = 40f }
        dialog.window?.setBackgroundDrawable(background)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            .setTextColor(Color.parseColor("#707A85"))
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            .setTextColor(Color.parseColor("#4792FF"))






    }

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
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("eventSearchQuery", searchQuery)
        outState.putString("eventSort", sort.name)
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
