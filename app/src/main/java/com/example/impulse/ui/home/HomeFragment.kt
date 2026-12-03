
package com.example.impulse.ui.home

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.data.model.Event
import com.example.impulse.data.model.UpcomingEvent
import com.example.impulse.data.repository.EventRepository.getAllEvents
import com.example.impulse.databinding.FragmentHomeBinding

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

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

        val upcomingEvents = listOf(
            UpcomingEvent(
                "ПН, 26 Ноября",
                "Уборка листьев",
                "9:00 - 11:00"
            ),
            UpcomingEvent(
                "ПН, 26 Ноября",
                "Уборка листьев",
                "9:00 - 11:00"
            ),
            UpcomingEvent(
                "ВТ, 27 Ноября",
                "Помощь животным",
                "12:00 - 14:00"
            ),
            UpcomingEvent(
                "СР, 28 Ноября",
                "Благотворительная акция",
                "15:00 - 17:00"
            ),
            UpcomingEvent(
                "ЧТ, 29 Ноября",
                "Сбор вещей",
                "10:00 - 12:00"
            )
        )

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
        val events = getAllEvents()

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
