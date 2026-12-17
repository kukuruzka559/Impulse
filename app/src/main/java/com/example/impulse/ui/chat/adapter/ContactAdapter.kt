package com.example.impulse.ui.chat.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.impulse.domain.model.Contact
import com.example.impulse.databinding.ItemContactBinding

class ContactAdapter(
    contacts: List<Contact>,
    private val selectionMode: Boolean = false,
    private val onClick: (Contact, Boolean) -> Unit
) : RecyclerView.Adapter<ContactAdapter.ContactViewHolder>() {

    private var contacts: List<Contact> = contacts
    private val selectedIds = mutableSetOf<Long>()

    fun submitContacts(items: List<Contact>) {
        contacts = items
        notifyDataSetChanged()
    }

    inner class ContactViewHolder(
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
            contactAvatar.text = contact.initials

            contactCheckbox.visibility =
                if (selectionMode) android.view.View.VISIBLE
                else android.view.View.GONE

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

            root.setOnClickListener {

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
        return contacts.filter { selectedIds.contains(it.id) }
    }
}
