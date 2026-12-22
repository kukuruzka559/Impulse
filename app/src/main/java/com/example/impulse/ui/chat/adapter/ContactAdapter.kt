package com.example.impulse.ui.chat.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.R
import com.example.impulse.databinding.ItemContactBinding
import com.example.impulse.domain.model.Contact
import com.example.impulse.ui.images.loadImpulseImage

class ContactAdapter(
    private var contacts: List<Contact>,
    private val selectionMode: Boolean = false,
    private val showAddAction: Boolean = false,
    private val onClick: (Contact, Boolean) -> Unit
) : RecyclerView.Adapter<ContactAdapter.ContactViewHolder>() {
    private val selectedIds = mutableSetOf<Long>()
    private val knownContacts = linkedMapOf<Long, Contact>().apply {
        contacts.forEach { put(it.id, it) }
    }

    fun submitContacts(items: List<Contact>) {
        val oldItems = contacts
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = oldItems.size
            override fun getNewListSize() = items.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                oldItems[oldItemPosition].id == items[newItemPosition].id
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                oldItems[oldItemPosition] == items[newItemPosition]
        })
        contacts = items
        items.forEach { knownContacts[it.id] = it }
        diff.dispatchUpdatesTo(this)
    }

    class ContactViewHolder(
        val binding: ItemContactBinding
    ) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ContactViewHolder {

        val binding = ItemContactBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return ContactViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ContactViewHolder,
        position: Int
    ) {
        val contact = contacts[position]

        with(holder.binding) {

            contactName.text = contact.name
            contactStatus.text = contact.status
            contactAvatar.loadImpulseImage(contact.avatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
            contactStatus.visibility = if (contact.status.isBlank()) View.GONE else View.VISIBLE
            contactDivider.visibility = if (position < contacts.lastIndex) View.VISIBLE else View.GONE

            contactCheckbox.visibility =
                if (selectionMode) View.VISIBLE
                else View.GONE
            contactAddButton.visibility =
                if (showAddAction) View.VISIBLE
                else View.GONE
            contactAddButton.setOnClickListener {
                if (showAddAction) onClick(contact, false)
            }

            contactCheckbox.setOnCheckedChangeListener(null)

            contactCheckbox.isChecked =
                selectedIds.contains(contact.id)

            contactCheckbox.setOnCheckedChangeListener { _, checked ->

                if (checked) {
                    selectedIds.add(contact.id)
                } else {
                    selectedIds.remove(contact.id)
                }

                onClick(contact, checked)
            }

            contactRow.setOnClickListener {

                if (selectionMode) {

                    val checked = !selectedIds.contains(contact.id)

                    contactCheckbox.isChecked = checked

                } else {
                    onClick(contact, false)
                }
            }
        }
    }

    override fun getItemCount() = contacts.size

    fun getSelectedContacts(): List<Contact> {
        return knownContacts.values.filter { selectedIds.contains(it.id) }
    }
}
