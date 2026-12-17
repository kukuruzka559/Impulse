package com.example.impulse.ui.chat

import androidx.lifecycle.ViewModel
import com.example.impulse.data.model.Chat
import com.example.impulse.data.model.Contact
import com.example.impulse.data.repository.ChatRepository
import com.example.impulse.data.repository.ContactRepository

class ChatViewModel : ViewModel() {
    fun getGroups(): List<Chat> = ChatRepository.groups
    fun getPersonalChats(): List<Chat> = ChatRepository.personalChats
    fun getContacts(): List<Contact> = ContactRepository.contacts
    fun addGroup(title: String, description: String) = ChatRepository.addGroup(title, description)
}
