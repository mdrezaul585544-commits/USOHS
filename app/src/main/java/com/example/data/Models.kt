package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MessageType {
    TEXT,
    WAVE,
    STICKER;

    companion object {
        fun fromRaw(raw: String?): MessageType {
            return entries.firstOrNull { it.name == raw } ?: TEXT
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserPrivateProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String? = null,
    val readReceiptsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserDirectoryEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val online: Boolean = true,
    val discoverable: Boolean = true,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val groupChat: Boolean = false,
    val title: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageSenderName: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadBy: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayTitle(currentUserId: String): String {
        if (groupChat && title.isNotBlank()) return title
        val peerUid = participantUids.firstOrNull { it != currentUserId }
        return if (peerUid != null) {
            participantNames[peerUid]?.takeIf { it.isNotBlank() } ?: "PulseChat User"
        } else {
            title.ifBlank { "Conversation" }
        }
    }

    fun peerUid(currentUserId: String): String? {
        return if (groupChat) null else participantUids.firstOrNull { it != currentUserId }
    }

    fun peerPhotoUrl(currentUserId: String): String? {
        val peer = peerUid(currentUserId) ?: return null
        return participantPhotos[peer]?.takeIf { it.isNotBlank() }
    }

    fun isUnreadFor(currentUserId: String): Boolean {
        return currentUserId in unreadBy
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String? = null,
    val text: String = "",
    val messageType: String = MessageType.TEXT.name,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: MessageType
        get() = MessageType.fromRaw(messageType)
}
