package com.example.impulse.ui.chat

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.impulse.R
import com.example.impulse.databinding.FragmentCreateGroupBinding
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.chat.adapter.ContactAdapter
import kotlinx.coroutines.launch

class CreateGroupFragment : Fragment(R.layout.fragment_create_group) {
    private var _binding: FragmentCreateGroupBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ContactAdapter
    private val viewModel: ChatViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentCreateGroupBinding.bind(view)
        adapter = ContactAdapter(emptyList(), selectionMode = true) { _, _ ->
            binding.selectedCount.text = "Выбрано: ${adapter.getSelectedContacts().size}"
        }
        binding.contactsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.contactsRecyclerView.adapter = adapter
        binding.backButton.setOnClickListener { findNavController().popBackStack() }
        binding.nextButton.setOnClickListener {
            val selected = adapter.getSelectedContacts()
            if (selected.isEmpty()) return@setOnClickListener
            findNavController().navigate(R.id.action_createGroupFragment_to_createGroupDetailsFragment, Bundle().apply {
                putStringArrayList("selectedContactNames", ArrayList(selected.map { it.name }))
                putLongArray("selectedContactIds", selected.map { it.id }.toLongArray())
            })
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.contacts.collect { state ->
                    if (state is ScreenState.Success) adapter.submitContacts(state.data)
                    else if (state is ScreenState.Error) state.cachedData?.let(adapter::submitContacts)
                }
            }
        }
        viewModel.searchContacts()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
