
package com.example.impulse.ui.home

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.data.model.Event
import com.example.impulse.databinding.FragmentHomeBinding

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentHomeBinding.bind(view)

        setupUpcomingEvents()
        setupEvents()
    }

    private fun setupUpcomingEvents() {

        val upcomingEvents = viewModel.getUpcomingEvents()

        binding.rvUpcomingEvents.apply {
            layoutManager = LinearLayoutManager(
                requireContext(),
                LinearLayoutManager.VERTICAL,
                false
            )

            adapter = UpcomingEventAdapter(upcomingEvents)

            isNestedScrollingEnabled = true
        }
    }

    private fun setupEvents() {
        val events = viewModel.getEvents()

//        val events = listOf(
//
//            Event(
//                title = "Рождественский благотворительный концерт",
//                description = "Встреча, где через живопись, письмо или музыку мы прославляем Творца и открываем свои таланты.",
//                date = "10 Ноября",
//                time = "10:10",
//                authorName = "Антон Горкин",
//                authorAvatar = R.drawable.ic_avatar_placeholder,
//                image = R.drawable.event_placeholder,
//                address = "ул. Кого-нибудь 45",
//                participants = 256
//            ),
//
//            Event(
//                title = "Вечер без гаджетов",
//                description = "Только мы, ковёр и пазл с сюжетом про большой ковчег. Вечер общения и интересных историй.",
//                date = "12 Ноября",
//                time = "18:00",
//                authorName = "Антон Горкин",
//                authorAvatar = R.drawable.ic_avatar_placeholder,
//                image = R.drawable.event_placeholder,
//                address = "ул. Центральная 12",
//                participants = 112
//            ),
//
//            Event(
//                title = "Помощь животным в приюте",
//                description = "Волонтёрская встреча. Поможем животным и пообщаемся с сотрудниками приюта.",
//                date = "15 Ноября",
//                time = "12:00",
//                authorName = "Антон Горкин",
//                authorAvatar = R.drawable.ic_avatar_placeholder,
//                image = R.drawable.event_placeholder,
//                address = "ул. Лесная 5",
//                participants = 84
//            )
//        )

        binding.eventsRecyclerView.apply {
            layoutManager = LinearLayoutManager(
                requireContext(),
                LinearLayoutManager.VERTICAL,
                false
            )

            adapter = EventAdapter(events)

            isNestedScrollingEnabled = true
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
