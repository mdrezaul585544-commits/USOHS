package com.example.data

import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID

interface MessengerBackend {
    fun observeOwnDirectoryEntry(userId: String): Flow<UserDirectoryEntry?>
    fun observeOwnPrivateProfile(userId: String): Flow<UserPrivateProfile?>
    fun observeDirectory(): Flow<List<UserDirectoryEntry>>
    fun observeConversations(userId: String): Flow<List<Conversation>>
    fun observeConversation(conversationId: String): Flow<Conversation?>
    fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>>

    suspend fun ensureUserProfiles(displayName: String, email: String?, photoUrl: String?): Result<Unit>
    suspend fun updateProfileSettings(
        displayName: String,
        bio: String,
        online: Boolean,
        discoverable: Boolean,
        readReceiptsEnabled: Boolean
    ): Result<Unit>

    suspend fun setOnlineStatus(online: Boolean): Result<Unit>
    suspend fun getOrCreateDirectConversation(currentUser: UserDirectoryEntry, peer: UserDirectoryEntry): Result<String>
    suspend fun createGroupConversation(
        currentUser: UserDirectoryEntry,
        peers: List<UserDirectoryEntry>,
        title: String
    ): Result<String>

    suspend fun sendMessage(
        conversation: Conversation,
        sender: UserDirectoryEntry,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        replyTo: ChatMessage? = null
    ): Result<Unit>

    suspend fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String): Result<Unit>
    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit>
    suspend fun markConversationRead(conversation: Conversation): Result<Unit>
}

class FirebaseMessengerBackend(
    private val repository: MessengerRepository
) : MessengerBackend {
    override fun observeOwnDirectoryEntry(userId: String) = repository.observeOwnDirectoryEntry(userId)
    override fun observeOwnPrivateProfile(userId: String) = repository.observeOwnPrivateProfile(userId)
    override fun observeDirectory() = repository.observeDirectory()
    override fun observeConversations(userId: String) = repository.observeConversations(userId)
    override fun observeConversation(conversationId: String) = repository.observeConversation(conversationId)
    override fun observeMessages(conversationId: String, userId: String) =
        repository.observeMessages(conversationId, userId)

    override suspend fun ensureUserProfiles(displayName: String, email: String?, photoUrl: String?) =
        repository.ensureUserProfiles(displayName, email, photoUrl)

    override suspend fun updateProfileSettings(
        displayName: String,
        bio: String,
        online: Boolean,
        discoverable: Boolean,
        readReceiptsEnabled: Boolean
    ) = repository.updateProfileSettings(displayName, bio, online, discoverable, readReceiptsEnabled)

    override suspend fun setOnlineStatus(online: Boolean) = repository.setOnlineStatus(online)

    override suspend fun getOrCreateDirectConversation(
        currentUser: UserDirectoryEntry,
        peer: UserDirectoryEntry
    ) = repository.getOrCreateDirectConversation(currentUser, peer)

    override suspend fun createGroupConversation(
        currentUser: UserDirectoryEntry,
        peers: List<UserDirectoryEntry>,
        title: String
    ) = repository.createGroupConversation(currentUser, peers, title)

    override suspend fun sendMessage(
        conversation: Conversation,
        sender: UserDirectoryEntry,
        text: String,
        messageType: MessageType,
        replyTo: ChatMessage?
    ) = repository.sendMessage(conversation, sender, text, messageType, replyTo)

    override suspend fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String) =
        repository.toggleReaction(conversationId, message, emoji)

    override suspend fun deleteMessage(conversationId: String, messageId: String) =
        repository.deleteMessage(conversationId, messageId)

    override suspend fun markConversationRead(conversation: Conversation) =
        repository.markConversationRead(conversation)
}

/**
 * Local in-memory preview session for the Demo User Login flow.
 * Allows testing chats, reactions, replies, groups, and live simulated peer responses
 * without requiring a Google account on the emulator.
 */
class DemoMessengerBackend : MessengerBackend {

    companion object {
        const val DEMO_USER_ID = "demo_alex_rivera"
        const val DEMO_USER_NAME = "Alex Rivera"
        const val DEMO_USER_EMAIL = "alex.demo@pulsechat.local"
    }

    private val demoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun tsOffset(secondsAgo: Long): Timestamp {
        return Timestamp(Date(System.currentTimeMillis() - secondsAgo * 1000L))
    }

    private val directoryFlow = MutableStateFlow(
        listOf(
            UserDirectoryEntry(
                id = DEMO_USER_ID,
                uid = DEMO_USER_ID,
                displayName = DEMO_USER_NAME,
                bio = "Testing real-time messages on PulseChat",
                online = true,
                discoverable = true,
                lastActiveAt = Timestamp.now(),
                createdAt = tsOffset(86400),
                updatedAt = Timestamp.now()
            ),
            UserDirectoryEntry(
                id = "demo_maya",
                uid = "demo_maya",
                displayName = "Maya Chen",
                bio = "Product designer & coffee fan",
                online = true,
                discoverable = true,
                lastActiveAt = tsOffset(20),
                createdAt = tsOffset(86400),
                updatedAt = tsOffset(20)
            ),
            UserDirectoryEntry(
                id = "demo_jordan",
                uid = "demo_jordan",
                displayName = "Jordan Brooks",
                bio = "Building cool things",
                online = true,
                discoverable = true,
                lastActiveAt = tsOffset(120),
                createdAt = tsOffset(86400),
                updatedAt = tsOffset(120)
            ),
            UserDirectoryEntry(
                id = "demo_sam",
                uid = "demo_sam",
                displayName = "Sam Patel",
                bio = "Always down for tacos",
                online = true,
                discoverable = true,
                lastActiveAt = tsOffset(300),
                createdAt = tsOffset(86400),
                updatedAt = tsOffset(300)
            ),
            UserDirectoryEntry(
                id = "demo_elena",
                uid = "demo_elena",
                displayName = "Elena Rostova",
                bio = "In a meeting, back soon",
                online = false,
                discoverable = true,
                lastActiveAt = tsOffset(3600),
                createdAt = tsOffset(86400),
                updatedAt = tsOffset(3600)
            )
        )
    )

    private val privateProfileFlow = MutableStateFlow(
        UserPrivateProfile(
            id = DEMO_USER_ID,
            uid = DEMO_USER_ID,
            email = DEMO_USER_EMAIL,
            readReceiptsEnabled = true,
            createdAt = tsOffset(86400),
            updatedAt = Timestamp.now()
        )
    )

    private val conversationsFlow = MutableStateFlow(
        listOf(
            Conversation(
                id = "dm_${DEMO_USER_ID}_demo_maya",
                participantUids = listOf(DEMO_USER_ID, "demo_maya"),
                participantNames = mapOf(DEMO_USER_ID to DEMO_USER_NAME, "demo_maya" to "Maya Chen"),
                participantPhotos = emptyMap(),
                groupChat = false,
                title = "",
                lastMessageText = "Welcome to PulseChat! Send a message to see live replies ✨",
                lastMessageSenderId = "demo_maya",
                lastMessageSenderName = "Maya Chen",
                lastMessageAt = tsOffset(45),
                unreadBy = listOf(DEMO_USER_ID),
                createdBy = "demo_maya",
                createdAt = tsOffset(7200),
                updatedAt = tsOffset(45)
            ),
            Conversation(
                id = "grp_demo_weekend",
                participantUids = listOf(DEMO_USER_ID, "demo_jordan", "demo_sam"),
                participantNames = mapOf(
                    DEMO_USER_ID to DEMO_USER_NAME,
                    "demo_jordan" to "Jordan Brooks",
                    "demo_sam" to "Sam Patel"
                ),
                participantPhotos = emptyMap(),
                groupChat = true,
                title = "Weekend Crew",
                lastMessageText = "Are we still on for Saturday morning?",
                lastMessageSenderId = "demo_jordan",
                lastMessageSenderName = "Jordan Brooks",
                lastMessageAt = tsOffset(900),
                unreadBy = emptyList(),
                createdBy = "demo_jordan",
                createdAt = tsOffset(14400),
                updatedAt = tsOffset(900)
            )
        )
    )

    private val messagesFlow = MutableStateFlow(
        mapOf(
            "dm_${DEMO_USER_ID}_demo_maya" to listOf(
                ChatMessage(
                    id = "demo_msg_1",
                    conversationId = "dm_${DEMO_USER_ID}_demo_maya",
                    senderId = "demo_maya",
                    senderName = "Maya Chen",
                    text = "Hey Alex! How's the new Messenger build coming along?",
                    messageType = MessageType.TEXT.name,
                    reactions = mapOf(DEMO_USER_ID to "👍"),
                    participantUids = listOf(DEMO_USER_ID, "demo_maya"),
                    createdAt = tsOffset(180),
                    updatedAt = tsOffset(120)
                ),
                ChatMessage(
                    id = "demo_msg_2",
                    conversationId = "dm_${DEMO_USER_ID}_demo_maya",
                    senderId = "demo_maya",
                    senderName = "Maya Chen",
                    text = "Welcome to PulseChat! Send a message to see live replies ✨",
                    messageType = MessageType.TEXT.name,
                    reactions = emptyMap(),
                    participantUids = listOf(DEMO_USER_ID, "demo_maya"),
                    createdAt = tsOffset(45),
                    updatedAt = tsOffset(45)
                )
            ),
            "grp_demo_weekend" to listOf(
                ChatMessage(
                    id = "demo_grp_1",
                    conversationId = "grp_demo_weekend",
                    senderId = "demo_sam",
                    senderName = "Sam Patel",
                    text = "Trail looks awesome this week!",
                    messageType = MessageType.TEXT.name,
                    reactions = mapOf("demo_jordan" to "🔥"),
                    participantUids = listOf(DEMO_USER_ID, "demo_jordan", "demo_sam"),
                    createdAt = tsOffset(1500),
                    updatedAt = tsOffset(1500)
                ),
                ChatMessage(
                    id = "demo_grp_2",
                    conversationId = "grp_demo_weekend",
                    senderId = "demo_jordan",
                    senderName = "Jordan Brooks",
                    text = "Are we still on for Saturday morning?",
                    messageType = MessageType.TEXT.name,
                    reactions = emptyMap(),
                    participantUids = listOf(DEMO_USER_ID, "demo_jordan", "demo_sam"),
                    createdAt = tsOffset(900),
                    updatedAt = tsOffset(900)
                )
            )
        )
    )

    override fun observeOwnDirectoryEntry(userId: String): Flow<UserDirectoryEntry?> =
        directoryFlow.map { list -> list.firstOrNull { it.uid == userId } }

    override fun observeOwnPrivateProfile(userId: String): Flow<UserPrivateProfile?> =
        privateProfileFlow

    override fun observeDirectory(): Flow<List<UserDirectoryEntry>> =
        directoryFlow.map { list ->
            list.filter { it.discoverable }.sortedWith(
                compareByDescending<UserDirectoryEntry> { it.online }
                    .thenBy { it.displayName.lowercase() }
            )
        }

    override fun observeConversations(userId: String): Flow<List<Conversation>> =
        conversationsFlow.map { list ->
            list.filter { userId in it.participantUids }
                .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }

    override fun observeConversation(conversationId: String): Flow<Conversation?> =
        conversationsFlow.map { list -> list.firstOrNull { it.id == conversationId } }

    override fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>> =
        messagesFlow.map { map ->
            map[conversationId].orEmpty().sortedBy { it.createdAt ?: Timestamp.now() }
        }

    override suspend fun ensureUserProfiles(displayName: String, email: String?, photoUrl: String?): Result<Unit> =
        Result.success(Unit)

    override suspend fun updateProfileSettings(
        displayName: String,
        bio: String,
        online: Boolean,
        discoverable: Boolean,
        readReceiptsEnabled: Boolean
    ): Result<Unit> {
        val cleanName = displayName.trim().ifBlank { DEMO_USER_NAME }.take(80)
        val cleanBio = bio.trim().take(160)
        directoryFlow.update { list ->
            list.map {
                if (it.uid == DEMO_USER_ID) {
                    it.copy(
                        displayName = cleanName,
                        bio = cleanBio,
                        online = online,
                        discoverable = discoverable,
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        privateProfileFlow.update { it.copy(readReceiptsEnabled = readReceiptsEnabled, updatedAt = Timestamp.now()) }
        return Result.success(Unit)
    }

    override suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        directoryFlow.update { list ->
            list.map { if (it.uid == DEMO_USER_ID) it.copy(online = online) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun getOrCreateDirectConversation(
        currentUser: UserDirectoryEntry,
        peer: UserDirectoryEntry
    ): Result<String> {
        val sortedUids = listOf(currentUser.uid, peer.uid).distinct().sorted()
        val convId = "dm_${sortedUids[0]}_${sortedUids[1]}"
        val existing = conversationsFlow.value.firstOrNull { it.id == convId }
        if (existing == null) {
            val now = Timestamp.now()
            val newConv = Conversation(
                id = convId,
                participantUids = sortedUids,
                participantNames = mapOf(currentUser.uid to currentUser.displayName, peer.uid to peer.displayName),
                participantPhotos = emptyMap(),
                groupChat = false,
                title = "",
                lastMessageText = "",
                lastMessageSenderId = "",
                lastMessageSenderName = "",
                lastMessageAt = now,
                unreadBy = emptyList(),
                createdBy = currentUser.uid,
                createdAt = now,
                updatedAt = now
            )
            conversationsFlow.update { it + newConv }
        }
        return Result.success(convId)
    }

    override suspend fun createGroupConversation(
        currentUser: UserDirectoryEntry,
        peers: List<UserDirectoryEntry>,
        title: String
    ): Result<String> {
        val cleanTitle = title.trim().ifBlank {
            peers.take(3).joinToString(", ") { it.displayName.split(" ").firstOrNull() ?: it.displayName }
        }.take(80)
        val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val allMembers = listOf(currentUser) + peers.filter { it.uid != currentUser.uid }.distinctBy { it.uid }
        val now = Timestamp.now()
        val newConv = Conversation(
            id = convId,
            participantUids = allMembers.map { it.uid },
            participantNames = allMembers.associate { it.uid to it.displayName },
            participantPhotos = emptyMap(),
            groupChat = true,
            title = cleanTitle,
            lastMessageText = "Group created",
            lastMessageSenderId = currentUser.uid,
            lastMessageSenderName = currentUser.displayName,
            lastMessageAt = now,
            unreadBy = emptyList(),
            createdBy = currentUser.uid,
            createdAt = now,
            updatedAt = now
        )
        conversationsFlow.update { it + newConv }
        return Result.success(convId)
    }

    override suspend fun sendMessage(
        conversation: Conversation,
        sender: UserDirectoryEntry,
        text: String,
        messageType: MessageType,
        replyTo: ChatMessage?
    ): Result<Unit> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Empty message"))
        val now = Timestamp.now()
        val msgId = "msg_${UUID.randomUUID().toString().take(12)}"
        val msg = ChatMessage(
            id = msgId,
            conversationId = conversation.id,
            senderId = sender.uid,
            senderName = sender.displayName,
            senderPhotoUrl = sender.photoUrl,
            text = cleanText,
            messageType = messageType.name,
            replyToMessageId = replyTo?.id,
            replyToSenderName = replyTo?.senderName,
            replyToText = replyTo?.text,
            reactions = emptyMap(),
            participantUids = conversation.participantUids,
            createdAt = now,
            updatedAt = now
        )
        messagesFlow.update { map ->
            val current = map[conversation.id].orEmpty()
            map + (conversation.id to (current + msg))
        }
        val preview = when (messageType) {
            MessageType.WAVE -> "👋 Waved!"
            MessageType.STICKER -> cleanText
            MessageType.TEXT -> cleanText.take(500)
        }
        conversationsFlow.update { list ->
            list.map { conv ->
                if (conv.id == conversation.id) {
                    conv.copy(
                        lastMessageText = preview,
                        lastMessageSenderId = sender.uid,
                        lastMessageSenderName = sender.displayName,
                        lastMessageAt = now,
                        updatedAt = now
                    )
                } else conv
            }
        }

        // Simulate a real-time peer response in Demo Preview Mode
        val responderUid = conversation.participantUids.firstOrNull { it != sender.uid }
        if (responderUid != null && sender.uid == DEMO_USER_ID) {
            val responderName = conversation.participantNames[responderUid] ?: "Maya Chen"
            demoScope.launch {
                delay(1100L)
                val replyBody = when {
                    messageType == MessageType.WAVE -> "Hey! 👋 Great to hear from you!"
                    messageType == MessageType.STICKER -> "Haha love it! $cleanText"
                    cleanText.contains("?") -> "Yes! Totally works for me 👍"
                    else -> "Got your message: \"$cleanText\" — real-time sync looks super smooth!"
                }
                val replyTime = Timestamp.now()
                val replyMsg = ChatMessage(
                    id = "msg_${UUID.randomUUID().toString().take(12)}",
                    conversationId = conversation.id,
                    senderId = responderUid,
                    senderName = responderName,
                    text = replyBody,
                    messageType = MessageType.TEXT.name,
                    reactions = emptyMap(),
                    participantUids = conversation.participantUids,
                    createdAt = replyTime,
                    updatedAt = replyTime
                )
                messagesFlow.update { map ->
                    val current = map[conversation.id].orEmpty()
                    map + (conversation.id to (current + replyMsg))
                }
                conversationsFlow.update { list ->
                    list.map { conv ->
                        if (conv.id == conversation.id) {
                            conv.copy(
                                lastMessageText = replyBody,
                                lastMessageSenderId = responderUid,
                                lastMessageSenderName = responderName,
                                lastMessageAt = replyTime,
                                updatedAt = replyTime
                            )
                        } else conv
                    }
                }
            }
        }

        return Result.success(Unit)
    }

    override suspend fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String): Result<Unit> {
        messagesFlow.update { map ->
            val updated = map[conversationId].orEmpty().map { m ->
                if (m.id == message.id) {
                    val next = m.reactions.toMutableMap()
                    if (next[DEMO_USER_ID] == emoji) next.remove(DEMO_USER_ID) else next[DEMO_USER_ID] = emoji
                    m.copy(reactions = next, updatedAt = Timestamp.now())
                } else m
            }
            map + (conversationId to updated)
        }
        return Result.success(Unit)
    }

    override suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        messagesFlow.update { map ->
            val updated = map[conversationId].orEmpty().filterNot { it.id == messageId }
            map + (conversationId to updated)
        }
        return Result.success(Unit)
    }

    override suspend fun markConversationRead(conversation: Conversation): Result<Unit> {
        conversationsFlow.update { list ->
            list.map { conv ->
                if (conv.id == conversation.id) {
                    conv.copy(unreadBy = conv.unreadBy.filter { it != DEMO_USER_ID })
                } else conv
            }
        }
        return Result.success(Unit)
    }
}
