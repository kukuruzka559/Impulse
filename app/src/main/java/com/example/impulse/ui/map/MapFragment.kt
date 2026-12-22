package com.example.impulse.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.impulse.R
import com.example.impulse.databinding.FragmentMapBinding
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.MapObjectTapListener
import com.yandex.runtime.image.ImageProvider
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

class MapFragment : Fragment(R.layout.fragment_map) {
    companion object { const val ARG_EVENT_ID = "eventId" }
    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MapViewModel by viewModels()
    private val tapListeners = mutableListOf<MapObjectTapListener>()
    private var currentEvents: List<Event> = emptyList()
    private var selectedEventCard: View? = null
    private var focusedEventId: Long? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentMapBinding.bind(view)
        setupMap()
        checkLocationPermission()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { state ->
                    when (state) {
                        is ScreenState.Success -> currentEvents = state.data
                        is ScreenState.Error -> {
                            currentEvents = state.cachedData.orEmpty()
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                        ScreenState.Empty -> currentEvents = emptyList()
                        ScreenState.Loading -> Unit
                    }
                    showEventMarkers()
                    focusRequestedEvent()
                }
            }
        }
    }

    private fun focusRequestedEvent() {
        val eventId = arguments?.getLong(ARG_EVENT_ID, -1L)?.takeIf { it > 0L } ?: return
        if (focusedEventId == eventId) return
        val event = currentEvents.firstOrNull { it.id == eventId } ?: return
        val latitude = event.latitude
        val longitude = event.longitude
        if (latitude == null || longitude == null) {
            Toast.makeText(requireContext(), R.string.event_no_coordinates, Toast.LENGTH_SHORT).show()
            focusedEventId = eventId
            return
        }
        focusedEventId = eventId
        binding.mapView.map.move(CameraPosition(Point(latitude, longitude), 16.0f, 0.0f, 0.0f))
        showEventCard(event)
    }

    private fun setupMap() {
        binding.mapView.map.move(CameraPosition(Point(53.9006, 27.5590), 12.0f, 0.0f, 0.0f))
    }

    private fun checkLocationPermission() {
        val context = context ?: return
        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun showEventMarkers() {
        val map = binding.mapView.map
        map.mapObjects.clear()
        tapListeners.clear()
        val markerImage = ImageProvider.fromResource(requireContext(), R.drawable.ic_map_marker_png)
        currentEvents.filter { it.latitude != null && it.longitude != null }.forEach { event ->
            val placemark = map.mapObjects.addPlacemark().apply {
                geometry = Point(event.latitude!!, event.longitude!!)
                setIcon(markerImage)
            }
            val listener = MapObjectTapListener { _, _ ->
                Toast.makeText(requireContext(), event.title, Toast.LENGTH_SHORT).show()
                showEventCard(event)
                true
            }
            tapListeners.add(listener)
            placemark.addTapListener(WeakReference(listener))
        }
    }

    private fun showEventCard(event: Event) {
        val card = requireView().findViewById<FrameLayout>(R.id.mapEventCard)
        val container = card.findViewById<LinearLayout>(R.id.eventCardContainer)
        val eventView = selectedEventCard ?: layoutInflater.inflate(R.layout.item_event, container, false).also {
            container.addView(it)
            selectedEventCard = it
        }

        eventView.findViewById<TextView>(R.id.tvEventTitle).text = event.title
        eventView.findViewById<TextView>(R.id.tvEventDescription).text = event.description
        eventView.findViewById<TextView>(R.id.tvEventDate).text = SimpleDateFormat("d MMMM", Locale("ru")).format(Date(event.startAtMillis))
        eventView.findViewById<TextView>(R.id.tvEventTime).text = SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(event.startAtMillis))
        eventView.findViewById<TextView>(R.id.tvAuthorName).text = event.authorName
        val authorAvatar = eventView.findViewById<android.widget.ImageView>(R.id.ivAuthorAvatar)
        authorAvatar.loadImpulseImage(event.authorAvatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
        val openAuthor = View.OnClickListener {
            if (event.authorId > 0L) findNavController().navigate(R.id.profileFragment, Bundle().apply {
                putLong(com.example.impulse.ui.profile.ProfileFragment.ARG_PROFILE_USER_ID, event.authorId)
            })
        }
        authorAvatar.setOnClickListener(openAuthor)
        eventView.findViewById<TextView>(R.id.tvAuthorName).setOnClickListener(openAuthor)
        eventView.findViewById<TextView>(R.id.tvEventAddress).text = event.location
        eventView.findViewById<TextView>(R.id.tvParticipants).text = event.participantsCount.toString()
        eventView.findViewById<android.widget.ImageView>(R.id.ivEventImage)
            .loadImpulseImage(event.imageUrl, R.drawable.event_placeholder)

        card.visibility = View.VISIBLE
        card.translationY = card.height.toFloat().coerceAtLeast(1f)
        card.animate().translationY(0f).setDuration(250).start()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onStart() {
        super.onStart()
        binding.mapView.onStart()
    }

    override fun onStop() {
        binding.mapView.onStop()
        super.onStop()
    }

    override fun onDestroyView() {
        tapListeners.clear()
        selectedEventCard = null
        focusedEventId = null
        _binding = null
        super.onDestroyView()
    }
}
