package com.example.impulse.ui.map


import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.impulse

.R
import com.example.impulse

.databinding.FragmentMapBinding
import com.yandex.mapkit.geometry.Point
import com.yandex.mapkit.map.CameraPosition
import com.yandex.mapkit.map.MapObjectTapListener
import com.yandex.runtime.image.ImageProvider
import java.lang.ref.WeakReference

class MapFragment : Fragment(R.layout.fragment_map) {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val tapListeners = mutableListOf<MapObjectTapListener>()

    private data class MapEvent(
        val title: String,
        val latitude: Double,
        val longitude: Double
    )

    private val events = listOf(
        MapEvent(
            "Уборка листьев",
            53.9006,
            27.5590
        ),
        MapEvent(
            "Помощь животным в приюте",
            53.9060,
            27.5660
        ),
        MapEvent(
            "Раздача флаеров о ВИЧ",
            53.8950,
            27.5500
        )
    )

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentMapBinding.bind(view)

        setupMap()
    }

    private fun setupMap() {
        val map = binding.mapView.map

        // Начальная позиция камеры — Минск
        map.move(
            CameraPosition(
                Point(53.9006, 27.5590),
                12.0f,
                0.0f,
                0.0f
            )
        )

        // Загружаем изображение маркера
        val markerImage = ImageProvider.fromResource(
            requireContext(),
            R.drawable.ic_map_marker_png
        )

        // Добавляем мероприятия
        events.forEach { event ->

            val placemark = map.mapObjects.addPlacemark()

            placemark.geometry = Point(
                event.latitude,
                event.longitude
            )

            placemark.setIcon(markerImage)

            val listener = MapObjectTapListener { _, _ ->

                Toast.makeText(
                    requireContext(),
                    event.title,
                    Toast.LENGTH_SHORT
                ).show()

                true
            }

            tapListeners.add(listener)
            placemark.addTapListener(WeakReference(listener))
        }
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
        _binding = null
        super.onDestroyView()
    }
}
