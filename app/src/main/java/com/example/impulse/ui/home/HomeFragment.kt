
package com.example.impulse.ui.home

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse

.R
import com.example.impulse

.adapter.EventAdapter
import com.example.impulse

.data.model.Event
import com.example.impulse

.databinding.FragmentHomeBinding

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        _binding = FragmentHomeBinding.bind(view)



        val events = listOf(
            Event(
                "Рождественский благотворительный концерт",
                "Встреча, где через живопись, письмо или музыку мы помогаем другим.",
                "ул. Кого-нибудь, 45",
                R.drawable.event_placeholder
            ),
            Event(
                "Уборка листьев",
                "Присоединяйтесь к экологической акции.",
                "Парк Победы",
                R.drawable.event_placeholder
            ),
            Event(
                "Помощь животным",
                "Помощь приюту для животных.",
                "Минск",
                R.drawable.event_placeholder
            )
        )

        binding.eventsRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.eventsRecyclerView.adapter =
            EventAdapter(events)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
