package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MessengerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    fun observeOwnPrivateProfile(userId: String): Flow<UserPrivateProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user private profile read." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserPrivateProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeOwnDirectoryEntry(userId: String): Flow<UserDirectoryEntry?> = flow {
        val uid = requireUserId()
        val path = "user_directory/$userId"
        emitAll(
            db.collection("user_directory").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserDirectoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDirectory(): Flow<List<UserDirectoryEntry>> = flow {
        val uid = requireUserId()
        val path = "user_directory"
        emitAll(
            db.collection("user_directory")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserDirectoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<UserDirectoryEntry> { it.online }
                            .thenBy { it.displayName.lowercase() }
                    )
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user conversation query." }
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending {
                        it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)
                    }
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId"
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user message observation." }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfiles(
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "PulseChat User" }.take(80)
            val safeEmail = email?.trim()?.takeIf { it.isNotBlank() }?.take(320)
            val safePhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)

            val privateRef = db.collection("users").document(uid)
            currentPath = privateRef.path
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "email" to safeEmail,
                    "readReceiptsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                privateRef.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                privateRef.update(updatePayload).await()
            }

            val dirRef = db.collection("user_directory").document(uid)
            currentPath = dirRef.path
            val dirSnap = dirRef.get().await()
            if (!dirSnap.exists()) {
                val dirPayload = mapOf(
                    "uid" to uid,
                    "displayName" to safeName,
                    "bio" to "Hey there! I'm on PulseChat.",
                    "photoUrl" to safePhoto,
                    "online" to true,
                    "discoverable" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                dirRef.set(dirPayload).await()
            } else {
                val updatePayload = buildMap<String, Any> {
                    put("online", true)
                    put("lastActiveAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                    if (safePhoto != null && dirSnap.getString("photoUrl").isNullOrBlank()) {
                        put("photoUrl", safePhoto)
                    }
                }
                dirRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileSettings(
        displayName: String,
        bio: String,
        online: Boolean,
        discoverable: Boolean,
        readReceiptsEnabled: Boolean
    ): Result<Unit> {
        var currentPath = "user_directory"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            val cleanBio = bio.trim().take(160)

            val dirRef = db.collection("user_directory").document(uid)
            currentPath = dirRef.path
            dirRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "online" to online,
                    "discoverable" to discoverable,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val privateRef = db.collection("users").document(uid)
            currentPath = privateRef.path
            privateRef.update(
                mapOf(
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "user_directory/$uid"
        return try {
            db.collection("user_directory").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun getOrCreateDirectConversation(
        currentUser: UserDirectoryEntry,
        peer: UserDirectoryEntry
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val sortedUids = listOf(uid, peer.uid).distinct().sorted()
        if (sortedUids.size < 2) {
            return Result.failure(IllegalArgumentException("Cannot create a conversation with yourself."))
        }
        val convId = "dm_${sortedUids[0]}_${sortedUids[1]}"
        val convRef = db.collection("conversations").document(convId)
        return try {
            val existingSnap = convRef.get().await()
            if (!existingSnap.exists()) {
                val namesMap = mapOf(
                    uid to currentUser.displayName.ifBlank { "Me" }.take(80),
                    peer.uid to peer.displayName.ifBlank { "PulseChat User" }.take(80)
                )
                val photosMap = buildMap<String, String> {
                    currentUser.photoUrl?.takeIf { it.isNotBlank() }?.let { put(uid, it) }
                    peer.photoUrl?.takeIf { it.isNotBlank() }?.let { put(peer.uid, it) }
                }
                val payload = mapOf(
                    "participantUids" to sortedUids,
                    "participantNames" to namesMap,
                    "participantPhotos" to photosMap,
                    "groupChat" to false,
                    "title" to "",
                    "lastMessageText" to "",
                    "lastMessageSenderId" to "",
                    "lastMessageSenderName" to "",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadBy" to emptyList<String>(),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                convRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        currentUser: UserDirectoryEntry,
        peers: List<UserDirectoryEntry>,
        title: String
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val distinctPeers = peers.filter { it.uid != uid }.distinctBy { it.uid }.take(19)
        if (distinctPeers.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one person for a group chat."))
        }
        val cleanTitle = title.trim().ifBlank {
            distinctPeers.take(3).joinToString(", ") { it.displayName.split(" ").firstOrNull() ?: it.displayName }
        }.take(80)

        val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        val convRef = db.collection("conversations").document(convId)
        return try {
            val allMembers = listOf(currentUser) + distinctPeers
            val participantUids = allMembers.map { it.uid }
            val namesMap = allMembers.associate { it.uid to it.displayName.ifBlank { "User" }.take(80) }
            val photosMap = buildMap<String, String> {
                allMembers.forEach { member ->
                    member.photoUrl?.takeIf { it.isNotBlank() }?.let { put(member.uid, it) }
                }
            }
            val payload = mapOf(
                "participantUids" to participantUids,
                "participantNames" to namesMap,
                "participantPhotos" to photosMap,
                "groupChat" to true,
                "title" to cleanTitle,
                "lastMessageText" to "Group created",
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to currentUser.displayName.ifBlank { "Me" }.take(80),
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadBy" to distinctPeers.map { it.uid },
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            convRef.set(payload).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        sender: UserDirectoryEntry,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        replyTo: ChatMessage? = null
    ): Result<Unit> {
        var currentPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
            require(conversation.id.isNotBlank()) { "Conversation ID missing." }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            currentPath = msgRef.path

            val safeSenderName = sender.displayName.ifBlank { "PulseChat User" }.take(80)
            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "senderPhotoUrl" to sender.photoUrl?.takeIf { it.isNotBlank() }?.take(1000),
                "text" to cleanText,
                "messageType" to messageType.name,
                "replyToMessageId" to replyTo?.id?.takeIf { it.isNotBlank() }?.take(128),
                "replyToSenderName" to replyTo?.senderName?.takeIf { it.isNotBlank() }?.take(80),
                "replyToText" to replyTo?.text?.takeIf { it.isNotBlank() }?.take(300),
                "reactions" to emptyMap<String, String>(),
                "participantUids" to conversation.participantUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(msgPayload).await()

            currentPath = convRef.path
            val preview = when (messageType) {
                MessageType.WAVE -> "👋 Waved!"
                MessageType.STICKER -> cleanText
                MessageType.TEXT -> cleanText.take(500)
            }
            val unreadOthers = conversation.participantUids.filter { it != uid }
            convRef.update(
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageSenderId" to uid,
                    "lastMessageSenderName" to safeSenderName,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadBy" to unreadOthers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        message: ChatMessage,
        emoji: String
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.id.isNotBlank()) { "Message ID cannot be blank." }
            val updatedReactions = message.reactions.toMutableMap()
            if (updatedReactions[uid] == emoji) {
                updatedReactions.remove(uid)
            } else {
                updatedReactions[uid] = emoji
            }
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(message.id)
                .update(
                    mapOf(
                        "reactions" to updatedReactions,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Message ID cannot be blank." }
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversation: Conversation): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid !in conversation.unreadBy) return Result.success(Unit)
        val path = "conversations/${conversation.id}"
        return try {
            val remainingUnread = conversation.unreadBy.filter { it != uid }
            db.collection("conversations").document(conversation.id)
                .update(
                    mapOf(
                        "unreadBy" to remainingUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
