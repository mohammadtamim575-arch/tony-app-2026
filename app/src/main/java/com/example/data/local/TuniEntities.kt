package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val relationship: String,
    val phone: String,
    val whatsapp: String,
    val avatarColorHex: Long
)

@Entity(tableName = "chat_messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sender: String,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val actionJson: String? = null,
    val isAiPlaceholder: Boolean = false
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
