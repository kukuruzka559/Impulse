package com.example.impulse.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.os.CancellationSignal
import android.text.TextUtils
import android.util.Log
import android.text.TextPaint
import android.graphics.Typeface
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.example.impulse.EventsApplication
import com.example.impulse.R
import com.example.impulse.databinding.FragmentMapBinding
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.chat.ChatViewModel
import com.example.impulse.ui.images.loadImpulseImage
import com.example.impulse.ui.news.NewsShareSheet
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import androidx.appcompat.app.AlertDialog
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.yandex.mapkit.Animation
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.IconStyle
import com.yandex.mapkit.map.MapObjectCollection
import com.yandex.mapkit.map.MapObjectTapListener
import com.yandex.mapkit.map.PlacemarkMapObject
import com.yandex.runtime.image.ImageProvider
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

class MapFragment : Fragment(R.layout.fragment_map) {
    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MapViewModel by viewModels()
    private val chatViewModel: ChatViewModel by viewModels()
    private val tapListeners = mutableListOf<MapObjectTapListener>()
    private var currentEvents: List<Event> = emptyList()
    private var searchQuery = ""
    private var cityQuery = ""
    private var showPastEvents = false
    private var selectedEventCard: View? = null
    private var selectedCardEvent: Event? = null
    private var eventCardDialog: BottomSheetDialog? = null
    private var focusedEventId: Long? = null

    private var eventObjects: MapObjectCollection? = null
    private var userObjects: MapObjectCollection? = null
    private var userPlacemark: PlacemarkMapObject? = null
    private var lastUserPoint: Point? = null
    private var lastLocationTime = 0L
    private var cameraCenteredOnUser = false
    private var locationUpdatesStarted = false
    private val locationCancellations = mutableListOf<CancellationSignal>()

    private var currentAvatarUrl: String? = null
    private var userIconProvider: ImageProvider? = null
    private var defaultIconProvider: ImageProvider? = null
    private var avatarLoadTarget: CustomTarget<Bitmap>? = null

    private val locationListener = LocationListenerCompat { location ->
        handleLocationUpdate(location)
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it } || hasLocationPermission()) {
            startUserLocation()
        } else {
            context?.let {
                Toast.makeText(it, "Без доступа к геолокации не получится показать ваше местоположение", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentMapBinding.bind(view)
        searchQuery = savedInstanceState?.getString(STATE_SEARCH_QUERY).orEmpty()
        cityQuery = savedInstanceState?.getString(STATE_CITY_QUERY).orEmpty()
        showPastEvents = savedInstanceState?.getBoolean(STATE_SHOW_PAST_EVENTS) ?: false
        setupMap()
        checkLocationPermission()
        lastUserPoint?.let(::updateUserMarker)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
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
                launch {
                    viewModel.currentUser.collect { user ->
                        updateAvatar(user?.avatarUrl)
                    }
                }
                launch {
                    viewModel.calendarEventIds.collect { updateSelectedEventCalendarButton() }
                }
                launch {
                    viewModel.joiningEventIds.collect { updateSelectedEventCalendarButton() }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        showEventMarkers()
    }

    val currentSearchQuery: String get() = searchQuery

    val isFilterActive: Boolean get() = cityQuery.isNotBlank() || showPastEvents

    fun showFilters() {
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
            isChecked = showPastEvents
            setPadding(0, dp(12), 0, dp(12))
        }
        content.addView(check)
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setView(content)
            .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Применить") { _, _ ->
                cityQuery = cityInput.text.toString().trim()
                showPastEvents = check.isChecked
                showEventMarkers()
                updateFilterButton()
            }.show()

        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.parseColor("#707A85"))
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.parseColor("#4792FF"))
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

    private fun updateFilterButton() {
        val color = if (isFilterActive) "#4792FF" else "#C0C5CC"
        (activity as? com.example.impulse.MainActivity)
            ?.findViewById<android.widget.ImageButton>(R.id.mapFilterButton)
            ?.imageTintList = android.content.res.ColorStateList.valueOf(Color.parseColor(color))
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
        val map = binding.mapView.map
        map.move(CameraPosition(Point(DEFAULT_LATITUDE, DEFAULT_LONGITUDE), DEFAULT_ZOOM, 0.0f, 0.0f))
        eventObjects = map.mapObjects.addCollection()
        userObjects = map.mapObjects.addCollection()
    }

    private fun checkLocationPermission() {
        if (hasLocationPermission()) {
            startUserLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun hasLocationPermission(): Boolean {
        val context = context ?: return false
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private fun startUserLocation() {
        if (locationUpdatesStarted || _binding == null || !hasLocationPermission()) return
        val context = context ?: return
        val manager = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        if (!LocationManagerCompat.isLocationEnabled(manager)) {
            Toast.makeText(context, "Включите геолокацию, чтобы показать ваше местоположение на карте", Toast.LENGTH_SHORT).show()
            return
        }
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { LocationManagerCompat.hasProvider(manager, it) }
        if (providers.isEmpty()) return

        locationUpdatesStarted = true
        providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.let(::handleLocationUpdate)

        val request = LocationRequestCompat.Builder(LOCATION_UPDATE_INTERVAL_MS)
            .setMinUpdateIntervalMillis(LOCATION_MIN_UPDATE_INTERVAL_MS)
            .setMinUpdateDistanceMeters(LOCATION_MIN_UPDATE_DISTANCE_METERS)
            .setQuality(LocationRequestCompat.QUALITY_BALANCED_POWER_ACCURACY)
            .build()
        val executor = ContextCompat.getMainExecutor(context)
        providers.forEach { provider ->
            runCatching {
                LocationManagerCompat.requestLocationUpdates(manager, provider, request, executor, locationListener)
            }
            val cancellationSignal = CancellationSignal()
            locationCancellations.add(cancellationSignal)
            runCatching {
                LocationManagerCompat.getCurrentLocation(manager, provider, cancellationSignal, executor) { location ->
                    if (location != null) handleLocationUpdate(location)
                }
            }
        }
    }

    private fun stopUserLocation() {
        locationCancellations.forEach { it.cancel() }
        locationCancellations.clear()
        if (!locationUpdatesStarted) return
        locationUpdatesStarted = false
        val manager = context?.applicationContext?.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        runCatching { LocationManagerCompat.removeUpdates(manager, locationListener) }
    }

    private fun handleLocationUpdate(location: Location) {
        if (_binding == null) return
        if (location.time < lastLocationTime) return
        lastLocationTime = location.time
        val point = Point(location.latitude, location.longitude)
        lastUserPoint = point
        updateUserMarker(point)
    }

    private fun updateUserMarker(point: Point) {
        val collection = userObjects ?: return
        val placemark = userPlacemark
        if (placemark == null) {
            val icon = userIconProvider ?: defaultUserIconProvider() ?: return
            userPlacemark = collection.addPlacemark(point, icon, userIconStyle())
        } else {
            placemark.geometry = point
        }
        if (!cameraCenteredOnUser) {
            cameraCenteredOnUser = true
            binding.mapView.map.move(
                CameraPosition(point, USER_LOCATION_ZOOM, 0f, 0f),
                Animation(Animation.Type.SMOOTH, 0.5f)
            )
        }
    }

    private fun userIconStyle() = IconStyle()
        .setAnchor(PointF(0.5f, 0.5f))
        .setZIndex(USER_MARKER_Z_INDEX)

    private fun updateAvatar(url: String?) {
        val normalizedUrl = url?.trim()?.takeIf { it.isNotBlank() }
        if (normalizedUrl == currentAvatarUrl && (normalizedUrl == null || userIconProvider != null)) return
        currentAvatarUrl = normalizedUrl
        userIconProvider = null
        applyUserMarkerIcon()
        avatarLoadTarget?.let { target -> runCatching { Glide.with(this).clear(target) } }
        avatarLoadTarget = null
        if (normalizedUrl == null) return
        val context = context ?: return
        val network = (context.applicationContext as? EventsApplication)?.container?.network ?: return
        val resolvedUrl = network.resolveImageUrl(normalizedUrl) ?: run {
            Log.w(TAG, "Cannot resolve user avatar URL: $normalizedUrl")
            currentAvatarUrl = null
            return
        }
        val cookies = network.cookiesFor(resolvedUrl)
        val model: Any = if (cookies.isEmpty()) {
            resolvedUrl.toString()
        } else {
            GlideUrl(
                resolvedUrl.toString(),
                LazyHeaders.Builder()
                    .addHeader("Cookie", cookies.joinToString("; ") { "${it.name}=${it.value}" })
                    .build()
            )
        }
        val markerSizePx = (USER_MARKER_SIZE_DP * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        val target = object : CustomTarget<Bitmap>(markerSizePx, markerSizePx) {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (_binding == null || currentAvatarUrl != normalizedUrl) return
                userIconProvider = ImageProvider.fromBitmap(buildUserMarkerBitmap(resource))
                applyUserMarkerIcon()
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                Log.w(TAG, "Failed to load user avatar: $resolvedUrl")
                if (currentAvatarUrl == normalizedUrl) {
                    userIconProvider = null
                    currentAvatarUrl = null
                    applyUserMarkerIcon()
                }
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit
        }
        avatarLoadTarget = target
        Glide.with(this)
            .asBitmap()
            .load(model)
            .into(target)
    }

    private fun applyUserMarkerIcon() {
        val placemark = userPlacemark
        if (placemark == null) {
            lastUserPoint?.let(::updateUserMarker)
            return
        }
        val icon = userIconProvider ?: defaultUserIconProvider() ?: return
        placemark.setIcon(icon, userIconStyle())
    }

    private fun defaultUserIconProvider(): ImageProvider? {
        defaultIconProvider?.let { return it }
        if (context == null) return null
        return ImageProvider.fromBitmap(buildUserMarkerBitmap(null)).also { defaultIconProvider = it }
    }

    private fun buildUserMarkerBitmap(avatar: Bitmap?): Bitmap {
        val context = requireContext()
        val density = resources.displayMetrics.density
        val size = (USER_MARKER_SIZE_DP * density).toInt().coerceAtLeast(1)
        val border = 3f * density
        val shadowOffset = 1.5f * density
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = size / 2f
        val radius = center - shadowOffset

        canvas.drawCircle(center, center + shadowOffset, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 })
        canvas.drawCircle(center, center, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val innerRadius = radius - border
        if (avatar != null) {
            val clip = Path().apply { addCircle(center, center, innerRadius, Path.Direction.CW) }
            val side = minOf(avatar.width, avatar.height)
            val left = (avatar.width - side) / 2
            val top = (avatar.height - side) / 2
            val src = Rect(left, top, left + side, top + side)
            val dst = RectF(center - innerRadius, center - innerRadius, center + innerRadius, center + innerRadius)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(avatar, src, dst, paint)
            canvas.restore()
        } else {
            canvas.drawCircle(center, center, innerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ContextCompat.getColor(context, R.color.color_accent_blue)
            })
            ContextCompat.getDrawable(context, R.drawable.ic_avatar_placeholder)?.mutate()?.let { icon ->
                icon.setTint(Color.WHITE)
                val iconSize = (innerRadius * 1.35f).toInt()
                val iconLeft = (center - iconSize / 2f).toInt()
                icon.setBounds(iconLeft, iconLeft, iconLeft + iconSize, iconLeft + iconSize)
                icon.draw(canvas)
            }
        }

        canvas.drawCircle(center, center, radius - border / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = border
            color = Color.WHITE
        })
        canvas.drawCircle(center, center, radius - density / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
            color = 0x22000000
        })
        return bitmap
    }

    private fun showEventMarkers() {
        val objects = eventObjects ?: return
        if (context == null) return
        objects.clear()
        tapListeners.clear()
        val query = searchQuery.trim()
        val city = cityQuery.trim()
        val now = System.currentTimeMillis()
        currentEvents.filter {
            it.latitude != null && it.longitude != null &&
                (query.isBlank() || it.title.contains(query, ignoreCase = true)) &&
                (city.isBlank() || it.location.contains(city, ignoreCase = true)) &&
                (showPastEvents || it.startAtMillis >= now)
        }.forEach { event ->
            val placemark = objects.addPlacemark().apply {
                geometry = Point(event.latitude!!, event.longitude!!)
                setIcon(ImageProvider.fromBitmap(buildEventMarkerBitmap(event.title)), eventIconStyle())
            }
            val listener = MapObjectTapListener { _, _ ->
                showEventCard(event)
                true
            }
            tapListeners.add(listener)
            placemark.addTapListener(WeakReference(listener))
        }
    }

    private fun eventIconStyle() = IconStyle()
        .setAnchor(PointF(0.5f, 0.5f))

    private fun buildEventMarkerBitmap(title: String): Bitmap {
        val density = resources.displayMetrics.density
        val maxTextWidth = 168f * density
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#30343B")
            textSize = 13f * density
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val visibleTitle = TextUtils.ellipsize(title, textPaint, maxTextWidth, TextUtils.TruncateAt.END).toString()
        val textWidth = textPaint.measureText(visibleTitle)
        val horizontalPadding = 12f * density
        val dotRadius = 4f * density
        val dotGap = 8f * density
        val width = (horizontalPadding * 2 + dotRadius * 2 + dotGap + textWidth)
            .toInt().coerceAtLeast((48f * density).toInt())
        val height = (38f * density).toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val top = 2f * density
        val bottom = height - 3f * density
        val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(3f * density, 0f, 1.5f * density, 0x33000000)
        }
        canvas.drawRoundRect(
            RectF(2f * density, top, width - 2f * density, bottom),
            12f * density,
            12f * density,
            backgroundPaint
        )
        canvas.drawCircle(
            horizontalPadding + 2f * density,
            (top + bottom) / 2f,
            dotRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ContextCompat.getColor(requireContext(), R.color.color_accent_blue)
            }
        )
        val fontMetrics = textPaint.fontMetrics
        val textY = (top + bottom - fontMetrics.ascent - fontMetrics.descent) / 2f
        canvas.drawText(visibleTitle, horizontalPadding + dotRadius * 2 + dotGap, textY, textPaint)
        return bitmap
    }

    private fun showEventCard(event: Event) {
        eventCardDialog?.dismiss()
        val context = requireContext()
        val card = LayoutInflater.from(context).inflate(R.layout.view_map_event_card, FrameLayout(context), false) as FrameLayout
        val container = card.findViewById<LinearLayout>(R.id.eventCardContainer)
        val eventView = LayoutInflater.from(context).inflate(R.layout.item_event, container, false)
        container.addView(eventView)
        selectedEventCard = eventView
        selectedCardEvent = event
        eventView.findViewById<View>(R.id.btnEditEvent).visibility = View.GONE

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

        eventView.findViewById<TextView>(R.id.tvParticipants).text = event.participantsCount.toString() + " участников"
        eventView.findViewById<android.widget.ImageView>(R.id.ivEventImage)
            .loadImpulseImage(event.imageUrl, R.drawable.event_placeholder)
        val addToCalendarButton = eventView.findViewById<MaterialButton>(R.id.btnAddToCalendar)
        bindAddToCalendarButton(addToCalendarButton, event)
        addToCalendarButton.setOnClickListener { addEventToCalendar(event) }
        eventView.findViewById<View>(R.id.btnEventLocation).setOnClickListener { showEventOnMap(event) }
        eventView.findViewById<View>(R.id.btnShareEvent).setOnClickListener {
            NewsShareSheet(this, chatViewModel, binding.root).show(event)
        }

        val dialog = BottomSheetDialog(context)
        eventCardDialog = dialog
        dialog.setContentView(card)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
        dialog.window?.setGravity(Gravity.BOTTOM)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.behavior.isDraggable = true
        dialog.setOnDismissListener {
            selectedEventCard = null
            selectedCardEvent = null
            if (eventCardDialog === dialog) eventCardDialog = null
        }
        dialog.show()
    }

    private fun calendarEventIds(): Set<Long> {
        val userId = viewModel.currentUser.value?.id ?: -1L
        return viewModel.calendarEventIds.value + currentEvents
            .asSequence()
            .filter { it.authorId == userId }
            .map { it.id }
            .toSet()
    }

    private fun updateSelectedEventCalendarButton() {
        val event = selectedCardEvent ?: return
        selectedEventCard?.findViewById<MaterialButton>(R.id.btnAddToCalendar)
            ?.let { bindAddToCalendarButton(it, event) }
    }

    private fun bindAddToCalendarButton(button: MaterialButton, event: Event) {
        val context = button.context
        val inCalendar = event.id in calendarEventIds()
        button.isEnabled = !inCalendar && event.id !in viewModel.joiningEventIds.value
        if (inCalendar) {
            button.text = context.getString(R.string.event_in_calendar)
            button.contentDescription = context.getString(R.string.event_in_calendar)
            button.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_secondary_button_background))
            button.setTextColor(ContextCompat.getColor(context, R.color.color_dark_gray))
            button.iconTint = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_dark_gray))
        } else {
            button.text = context.getString(R.string.event_add_to_calendar)
            button.contentDescription = context.getString(R.string.event_add_to_calendar)
            button.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_accent_blue))
            button.setTextColor(ContextCompat.getColor(context, R.color.color_white))
            button.iconTint = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_white))
        }
    }

    private fun addEventToCalendar(event: Event) {
        if (event.id in calendarEventIds() || event.id in viewModel.joiningEventIds.value) return
        if (event.authorId == (viewModel.currentUser.value?.id ?: -1L)) {
            Toast.makeText(requireContext(), R.string.event_own_join_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        viewModel.markJoining(event.id)
        updateSelectedEventCalendarButton()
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

    private fun showEventOnMap(event: Event) {
        val latitude = event.latitude
        val longitude = event.longitude
        if (latitude == null || longitude == null) {
            Toast.makeText(requireContext(), R.string.event_no_coordinates, Toast.LENGTH_SHORT).show()
            return
        }
        focusedEventId = event.id
        binding.mapView.map.move(CameraPosition(Point(latitude, longitude), 16.0f, 0.0f, 0.0f))
        eventCardDialog?.dismiss()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SEARCH_QUERY, searchQuery)
        outState.putString(STATE_CITY_QUERY, cityQuery)
        outState.putBoolean(STATE_SHOW_PAST_EVENTS, showPastEvents)
    }

    override fun onStart() {
        super.onStart()
        _binding?.mapView?.onStart()
        if (hasLocationPermission()) startUserLocation()
    }

    override fun onStop() {
        stopUserLocation()
        _binding?.mapView?.onStop()
        super.onStop()
    }

    override fun onDestroyView() {
        eventCardDialog?.dismiss()
        eventCardDialog = null
        selectedEventCard = null
        selectedCardEvent = null
        stopUserLocation()
        avatarLoadTarget?.let { target -> runCatching { Glide.with(this).clear(target) } }
        avatarLoadTarget = null
        tapListeners.clear()
        selectedEventCard = null
        eventObjects = null
        userObjects = null
        userPlacemark = null
        cameraCenteredOnUser = false
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private const val TAG = "MapFragment"
        private const val STATE_SEARCH_QUERY = "mapSearchQuery"
        private const val STATE_CITY_QUERY = "mapCityQuery"
        private const val STATE_SHOW_PAST_EVENTS = "mapShowPastEvents"
        private const val DEFAULT_LATITUDE = 53.9006
        private const val DEFAULT_LONGITUDE = 27.5590
        private const val DEFAULT_ZOOM = 12.0f
        private const val USER_LOCATION_ZOOM = 16.0f
        private const val USER_MARKER_Z_INDEX = 100f
        private const val USER_MARKER_SIZE_DP = 48f
        private const val LOCATION_UPDATE_INTERVAL_MS = 5_000L
        private const val LOCATION_MIN_UPDATE_INTERVAL_MS = 2_000L
        private const val LOCATION_MIN_UPDATE_DISTANCE_METERS = 5f
    }
}
