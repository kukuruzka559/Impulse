package com.example.impulse.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.os.CancellationSignal
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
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
import com.example.impulse.MainActivity
import com.example.impulse.R
import com.example.impulse.databinding.FragmentMapBinding
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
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
import kotlin.math.ceil
import kotlinx.coroutines.launch

class MapFragment : Fragment(R.layout.fragment_map) {
    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MapViewModel by viewModels()
    private val tapListeners = mutableListOf<MapObjectTapListener>()
    private var allEvents: List<Event> = emptyList()
    private var currentEvents: List<Event> = emptyList()
    private var selectedEventCard: View? = null
    private var selectedEventId: Long? = null
    private var focusedEventId: Long? = null
    private var searchQuery = ""
    private var cityQuery = ""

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
    private val eventMarkerIcons = mutableMapOf<Pair<Long, Boolean>, EventMarkerIcon>()
    private val eventPlacemarks = mutableMapOf<Long, PlacemarkMapObject>()

    private data class EventMarkerIcon(val provider: ImageProvider, val anchor: PointF)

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
        searchQuery = savedInstanceState?.getString(KEY_SEARCH_QUERY).orEmpty()
        cityQuery = savedInstanceState?.getString(KEY_CITY_QUERY).orEmpty()
        (activity as? MainActivity)?.setMapFilterActive(hasActiveFilter)
        setupMap()
        checkLocationPermission()
        lastUserPoint?.let(::updateUserMarker)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { state ->
                    when (state) {
                        is ScreenState.Success -> allEvents = state.data
                        is ScreenState.Error -> {
                            allEvents = state.cachedData.orEmpty()
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                        ScreenState.Empty -> allEvents = emptyList()
                        ScreenState.Loading -> Unit
                    }
                    renderEvents()
                }
                launch {
                    viewModel.currentUser.collect { user ->
                        updateAvatar(user?.avatarUrl)
                    }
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

    val hasActiveFilter: Boolean get() = cityQuery.isNotBlank()

    fun showFilters() {
        if (_binding == null) return
        val content = dialogContent("Фильтры", "Укажи город, чтобы показать мероприятия из него")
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
        val dialog = MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Impulse_NewsDialog)
            .setView(content)
            .setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_news_sort_dialog))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Применить") { _, _ ->
                cityQuery = cityInput.text.toString().trim()
                (activity as? MainActivity)?.setMapFilterActive(hasActiveFilter)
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
        currentEvents = allEvents.filter { event ->
            event.startAtMillis >= now &&
                (city.isBlank() || event.location.contains(city, ignoreCase = true)) &&
                (query.isBlank() ||
                    event.title.contains(query, true) ||
                    event.description.contains(query, true))
        }
        val selectedId = selectedEventId
        if (selectedId != null && currentEvents.none { it.id == selectedId }) {
            hideEventCard()
        }
        showEventMarkers()
        focusRequestedEvent()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SEARCH_QUERY, searchQuery)
        outState.putString(KEY_CITY_QUERY, cityQuery)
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
        if (url == currentAvatarUrl && (url.isNullOrBlank() || userIconProvider != null)) return
        currentAvatarUrl = url
        avatarLoadTarget?.let { target -> runCatching { Glide.with(this).clear(target) } }
        avatarLoadTarget = null
        if (url.isNullOrBlank()) {
            userIconProvider = null
            applyUserMarkerIcon()
            return
        }
        val context = context ?: return
        val network = (context.applicationContext as? EventsApplication)?.container?.network ?: return
        val resolvedUrl = network.resolveImageUrl(url) ?: return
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
        val target = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (_binding == null || currentAvatarUrl != url) return
                userIconProvider = ImageProvider.fromBitmap(buildUserMarkerBitmap(resource))
                applyUserMarkerIcon()
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (currentAvatarUrl == url) {
                    userIconProvider = null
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
        val placemark = userPlacemark ?: return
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
        val context = context ?: return
        objects.clear()
        tapListeners.clear()
        eventPlacemarks.clear()
        eventMarkerIcons.clear()
        currentEvents.filter { it.latitude != null && it.longitude != null }.forEach { event ->
            val selected = event.id == selectedEventId
            val icon = eventMarkerIcon(event, selected)
            val placemark = objects.addPlacemark().apply {
                geometry = Point(event.latitude!!, event.longitude!!)
                setIcon(icon.provider, eventMarkerStyle(icon, selected))
            }
            eventPlacemarks[event.id] = placemark
            val listener = MapObjectTapListener { _, _ ->
                showEventCard(event)
                true
            }
            tapListeners.add(listener)
            placemark.addTapListener(WeakReference(listener))
        }
    }

    private fun eventMarkerIcon(event: Event, selected: Boolean): EventMarkerIcon =
        eventMarkerIcons.getOrPut(event.id to selected) {
            buildEventMarkerIcon(event.title.ifBlank { "Мероприятие" }, selected)
        }

    private fun eventMarkerStyle(icon: EventMarkerIcon, selected: Boolean) = IconStyle()
        .setAnchor(icon.anchor)
        .setZIndex(if (selected) EVENT_MARKER_SELECTED_Z_INDEX else EVENT_MARKER_Z_INDEX)

    private fun updateMarkerSelection() {
        currentEvents.forEach { event ->
            val placemark = eventPlacemarks[event.id] ?: return@forEach
            val selected = event.id == selectedEventId
            val icon = eventMarkerIcon(event, selected)
            placemark.setIcon(icon.provider, eventMarkerStyle(icon, selected))
        }
    }

    private fun buildEventMarkerIcon(title: String, selected: Boolean): EventMarkerIcon {
        val context = requireContext()
        val metrics = resources.displayMetrics
        val density = metrics.density
        val shadowPad = 8f * density
        val padH = 9f * density
        val padV = 8f * density
        val iconSize = 30f * density
        val gap = 8f * density
        val maxTextWidth = (160f * density).toInt().coerceAtLeast(1)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, metrics)
            color = Color.parseColor("#464B52")
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textLayout = StaticLayout.Builder
            .obtain(title, 0, title.length, textPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.05f)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setEllipsizedWidth(maxTextWidth)
            .build()

        var textWidth = 0f
        for (line in 0 until textLayout.lineCount) {
            textWidth = maxOf(textWidth, textLayout.getLineWidth(line))
        }
        val textBlockWidth = ceil(textWidth).toInt().coerceIn(1, maxTextWidth)
        val contentWidth = ceil(padH + iconSize + gap + textBlockWidth + padH).toInt()
        val contentHeight = ceil(maxOf(iconSize, textLayout.height.toFloat()) + padV * 2f).toInt()
        val shadowPadding = ceil(shadowPad).toInt()
        val bitmap = Bitmap.createBitmap(
            contentWidth + shadowPadding * 2,
            contentHeight + shadowPadding * 2,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)

        val rect = RectF(
            shadowPad,
            shadowPad,
            shadowPad + contentWidth,
            shadowPad + contentHeight
        )
        val radius = contentHeight / 2f
        canvas.drawRoundRect(
            RectF(rect.left, rect.top + 2f * density, rect.right, rect.bottom + 2f * density),
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x33000000
                maskFilter = BlurMaskFilter(4f * density, BlurMaskFilter.Blur.NORMAL)
            }
        )
        canvas.drawRoundRect(
            rect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )

        val circleCx = rect.left + padH + iconSize / 2f
        val circleCy = rect.top + contentHeight / 2f
        canvas.drawCircle(
            circleCx,
            circleCy,
            iconSize / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4792FF") }
        )
        ContextCompat.getDrawable(context, R.drawable.ic_map_marker)?.mutate()?.let { pin ->
            pin.setTint(Color.WHITE)
            val pinSize = (iconSize * 0.62f).toInt()
            val pinLeft = (circleCx - pinSize / 2f).toInt()
            val pinTop = (circleCy - pinSize / 2f).toInt()
            pin.setBounds(pinLeft, pinTop, pinLeft + pinSize, pinTop + pinSize)
            pin.draw(canvas)
        }

        val textLeft = rect.left + padH + iconSize + gap
        val textTop = rect.top + (contentHeight - textLayout.height) / 2f
        canvas.save()
        canvas.translate(textLeft, textTop)
        textLayout.draw(canvas)
        canvas.restore()

        if (selected) {
            val stroke = 2f * density
            val inset = stroke / 2f
            canvas.drawRoundRect(
                RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset),
                radius - inset,
                radius - inset,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    color = Color.parseColor("#4792FF")
                }
            )
        }

        val anchorY = (shadowPad + contentHeight) / bitmap.height.toFloat()
        return EventMarkerIcon(ImageProvider.fromBitmap(bitmap), PointF(0.5f, anchorY))
    }

    private fun showEventCard(event: Event) {
        val card = _binding?.root?.findViewById<SwipeDismissFrameLayout>(R.id.mapEventCard) ?: return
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
        val authorAvatar = eventView.findViewById<ImageView>(R.id.ivAuthorAvatar)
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
        eventView.findViewById<ImageView>(R.id.ivEventImage)
            .loadImpulseImage(event.imageUrl, R.drawable.event_placeholder)

        card.onDismiss = {
            selectedEventId = null
            updateMarkerSelection()
        }
        selectedEventId = event.id
        updateMarkerSelection()

        if (card.visibility != View.VISIBLE) {
            card.animate().cancel()
            card.translationY = dp(600).toFloat()
            card.visibility = View.VISIBLE
            card.animate().translationY(0f).setDuration(250).start()
        } else {
            card.animate().cancel()
            card.translationY = 0f
        }
    }

    private fun hideEventCard() {
        val card = _binding?.root?.findViewById<View>(R.id.mapEventCard) ?: return
        card.animate().cancel()
        card.translationY = 0f
        card.visibility = View.GONE
        selectedEventId = null
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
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
        stopUserLocation()
        avatarLoadTarget?.let { target -> runCatching { Glide.with(this).clear(target) } }
        avatarLoadTarget = null
        tapListeners.clear()
        selectedEventCard = null
        selectedEventId = null
        eventObjects = null
        userObjects = null
        userPlacemark = null
        eventPlacemarks.clear()
        eventMarkerIcons.clear()
        cameraCenteredOnUser = false
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private const val KEY_SEARCH_QUERY = "map_search_query"
        private const val KEY_CITY_QUERY = "map_city_query"
        private const val DEFAULT_LATITUDE = 53.9006
        private const val DEFAULT_LONGITUDE = 27.5590
        private const val DEFAULT_ZOOM = 12.0f
        private const val USER_LOCATION_ZOOM = 16.0f
        private const val EVENT_MARKER_Z_INDEX = 10f
        private const val EVENT_MARKER_SELECTED_Z_INDEX = 20f
        private const val USER_MARKER_Z_INDEX = 100f
        private const val USER_MARKER_SIZE_DP = 48f
        private const val LOCATION_UPDATE_INTERVAL_MS = 5_000L
        private const val LOCATION_MIN_UPDATE_INTERVAL_MS = 2_000L
        private const val LOCATION_MIN_UPDATE_DISTANCE_METERS = 5f
    }
}
