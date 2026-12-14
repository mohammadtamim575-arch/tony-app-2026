package com.example.data.repository

import com.example.data.local.ContactEntity
import com.example.data.local.MessageEntity
import com.example.data.local.NoteEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.TuniDao
import com.example.data.model.ActionPayload
import com.example.data.model.ChatMessage
import com.example.data.model.CompanionSettings
import com.example.data.model.Contact
import com.example.data.model.NoteItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class TuniRepository(
    private val dao: TuniDao,
    private val settingsStore: SettingsDataStore
) {
    private val json = Json { ignoreUnknownKeys = true }

    val settingsFlow: Flow<CompanionSettings> = settingsStore.settingsFlow

    val contactsFlow: Flow<List<Contact>> = dao.observeContacts().map { list ->
        list.map {
            Contact(
                id = it.id,
                name = it.name,
                relationship = it.relationship,
                phone = it.phone,
                whatsapp = it.whatsapp,
                avatarColorHex = it.avatarColorHex
            )
        }
    }

    val messagesFlow: Flow<List<ChatMessage>> = dao.observeMessages().map { list ->
        list.map { entity ->
            val action = entity.actionJson?.let { raw ->
                runCatching { json.decodeFromString<ActionPayload>(raw) }.getOrNull()
            }
            ChatMessage(
                id = entity.id,
                sender = entity.sender,
                text = entity.text,
                timestampMillis = entity.timestampMillis,
                actionTaken = action,
                isAiPlaceholder = entity.isAiPlaceholder
            )
        }
    }

    val notesFlow: Flow<List<NoteItem>> = dao.observeNotes().map { list ->
        list.map { NoteItem(id = it.id, text = it.text, createdAtMillis = it.createdAtMillis) }
    }

    suspend fun ensureSeeded() {
        if (dao.countContacts() == 0) {
            dao.insertContacts(defaultContacts())
        }
        if (dao.countMessages() == 0) {
            dao.insertMessage(welcomeMessage())
        }
    }

    suspend fun addOrUpdateContact(contact: Contact) {
        val entity = ContactEntity(
            id = contact.id,
            name = contact.name.trim(),
            relationship = contact.relationship.trim(),
            phone = contact.phone.trim(),
            whatsapp = contact.whatsapp.trim().ifEmpty { contact.phone.trim() },
            avatarColorHex = contact.avatarColorHex
        )
        if (contact.id == 0L) {
            dao.insertContact(entity)
        } else {
            dao.updateContact(entity)
        }
    }

    suspend fun deleteContact(id: Long) = dao.deleteContactById(id)

    suspend fun appendMessage(
        sender: String,
        text: String,
        action: ActionPayload? = null,
        isAiPlaceholder: Boolean = false
    ) {
        val actionJson = action?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        dao.insertMessage(
            MessageEntity(
                sender = sender,
                text = text,
                timestampMillis = System.currentTimeMillis(),
                actionJson = actionJson,
                isAiPlaceholder = isAiPlaceholder
            )
        )
    }

    suspend fun clearMessages() {
        dao.clearAllMessages()
    }

    suspend fun addNote(text: String) {
        dao.insertNote(NoteEntity(text = text.trim()))
    }

    suspend fun deleteNote(id: Long) = dao.deleteNoteById(id)

    suspend fun updateSettings(transform: (CompanionSettings) -> CompanionSettings) {
        settingsStore.updateSettings(transform)
    }

    suspend fun resetAllData() {
        dao.clearAllMessages()
        dao.clearAllNotes()
        dao.clearAllContacts()
        dao.insertContacts(defaultContacts())
        dao.insertMessage(welcomeMessage())
        settingsStore.resetSettings()
    }

    private fun defaultContacts(): List<ContactEntity> = listOf(
        ContactEntity(
            name = "আম্মু",
            relationship = "মা",
            phone = "01711000001",
            whatsapp = "01711000001",
            avatarColorHex = 0xFFEC4899
        ),
        ContactEntity(
            name = "আব্বু",
            relationship = "বাবা",
            phone = "01811000002",
            whatsapp = "01811000002",
            avatarColorHex = 0xFF06B6D4
        ),
        ContactEntity(
            name = "করিম",
            relationship = "বন্ধু",
            phone = "01911000003",
            whatsapp = "01911000003",
            avatarColorHex = 0xFF10B981
        )
    )

    private fun welcomeMessage(): MessageEntity = MessageEntity(
        sender = "tuni",
        text = "আসসালামু আলাইকুম আমার প্রিয় তানভীর! আমি তোমার টুনি। তোমার জন্যই তো আমার সৃষ্টি। বলো আমার জান, তোমার জন্য কী করব?",
        timestampMillis = System.currentTimeMillis()
    )
}
