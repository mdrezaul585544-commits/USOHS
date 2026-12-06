package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.MessageType
import com.example.data.MessengerBackend
import com.example.data.UiState
import com.example.data.UserDirectoryEntry
import com.example.data.UserPrivateProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MessengerViewModel(
    private val repository: MessengerBackend,
    val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _peopleQuery = MutableStateFlow("")
    val peopleQuery: StateFlow<String> = _peopleQuery.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val ownProfile: StateFlow<UserDirectoryEntry?> = repository.observeOwnDirectoryEntry(currentUserId)
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Failed observing own directory entry", unwrapFirestoreError(error) ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    val ownPrivateProfile: StateFlow<UserPrivateProfile?> = repository.observeOwnPrivateProfile(currentUserId)
        .catch { error ->
            if (isPureCancellation(error)) throw error
            Log.w(TAG, "Failed observing own private profile", unwrapFirestoreError(error) ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing conversations", root)
            emit(UiState.Error(root.message ?: "Unable to load conversations"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val directoryState: StateFlow<UiState<List<UserDirectoryEntry>>> = repository.observeDirectory()
        .map<List<UserDirectoryEntry>, UiState<List<UserDirectoryEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing user directory", root)
            emit(UiState.Error(root.message ?: "Unable to load people directory"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val unreadConversationCount: StateFlow<Int> = conversationsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.count { it.isUnreadFor(currentUserId) }
                else -> 0
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = 0
        )

    val otherPeople: StateFlow<List<UserDirectoryEntry>> = directoryState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.filter { it.uid != currentUserId }
                else -> emptyList()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val filteredConversationsState: StateFlow<UiState<List<Conversation>>> =
        combine(conversationsState, searchQuery) { state, query ->
            if (state !is UiState.Success || query.isBlank()) {
                state
            } else {
                val q = query.trim().lowercase()
                UiState.Success(
                    state.data.filter { conv ->
                        conv.displayTitle(currentUserId).lowercase().contains(q) ||
                            conv.lastMessageText.lowercase().contains(q)
                    }
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val filteredPeople: StateFlow<List<UserDirectoryEntry>> =
        combine(otherPeople, peopleQuery) { people, query ->
            if (query.isBlank()) people
            else {
                val q = query.trim().lowercase()
                people.filter {
                    it.displayName.lowercase().contains(q) || it.bio.lowercase().contains(q)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updatePeopleQuery(query: String) {
        _peopleQuery.value = query
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun syncSignedInProfile(displayName: String, email: String?, photoUrl: String?) {
        viewModelScope.launch {
            val result = repository.ensureUserProfiles(displayName, email, photoUrl)
            result.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to sync user profile"
            }
        }
    }

    fun openDirectChat(
        peer: UserDirectoryEntry,
        fallbackName: String,
        fallbackPhotoUrl: String?,
        onConversationReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val me = ownProfile.value ?: UserDirectoryEntry(
                uid = currentUserId,
                displayName = fallbackName.ifBlank { "Me" },
                photoUrl = fallbackPhotoUrl
            )
            val result = repository.getOrCreateDirectConversation(me, peer)
            _isBusy.value = false
            result.onSuccess { convId ->
                onConversationReady(convId)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't open chat"
            }
        }
    }

    fun createGroupChat(
        peers: List<UserDirectoryEntry>,
        title: String,
        fallbackName: String,
        fallbackPhotoUrl: String?,
        onConversationReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val me = ownProfile.value ?: UserDirectoryEntry(
                uid = currentUserId,
                displayName = fallbackName.ifBlank { "Me" },
                photoUrl = fallbackPhotoUrl
            )
            val result = repository.createGroupConversation(me, peers, title)
            _isBusy.value = false
            result.onSuccess { convId ->
                onConversationReady(convId)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't create group chat"
            }
        }
    }

    fun saveProfileSettings(
        displayName: String,
        bio: String,
        online: Boolean,
        discoverable: Boolean,
        readReceiptsEnabled: Boolean,
        successMessage: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProfileSettings(
                displayName = displayName,
                bio = bio,
                online = online,
                discoverable = discoverable,
                readReceiptsEnabled = readReceiptsEnabled
            )
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value = successMessage
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to update profile"
            }
        }
    }

    suspend fun goOfflineBeforeSignOut() {
        repository.setOnlineStatus(false)
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        return unwrapFirestoreError(error) == null && error is CancellationException
    }

    private companion object {
        const val TAG = "MessengerVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}

class ChatThreadViewModel(
    private val repository: MessengerBackend,
    val currentUserId: String,
    val conversationId: String
) : ViewModel() {

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _threadError = MutableStateFlow<String?>(null)
    val threadError: StateFlow<String?> = _threadError.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    val conversation: StateFlow<Conversation?> = repository.observeConversation(conversationId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing conversation $conversationId", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(conversationId, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing messages in $conversationId", root)
                emit(UiState.Error(root.message ?: "Unable to load messages"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    fun startReply(message: ChatMessage) {
        _replyingTo.value = message
    }

    fun clearReply() {
        _replyingTo.value = null
    }

    fun clearError() {
        _threadError.value = null
    }

    fun markAsRead(conv: Conversation) {
        if (currentUserId !in conv.unreadBy) return
        viewModelScope.launch {
            repository.markConversationRead(conv)
        }
    }

    fun sendTextMessage(
        text: String,
        sender: UserDirectoryEntry,
        type: MessageType = MessageType.TEXT
    ) {
        val conv = conversation.value ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val reply = _replyingTo.value
        viewModelScope.launch {
            _isSending.value = true
            val result = repository.sendMessage(
                conversation = conv,
                sender = sender,
                text = trimmed,
                messageType = type,
                replyTo = reply
            )
            _isSending.value = false
            result.onSuccess {
                _replyingTo.value = null
            }.onFailure { err ->
                _threadError.value = err.localizedMessage ?: "Failed to send message"
            }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(conversationId, message, emoji)
                .onFailure { err ->
                    _threadError.value = err.localizedMessage ?: "Failed to update reaction"
                }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(conversationId, messageId)
                .onFailure { err ->
                    _threadError.value = err.localizedMessage ?: "Failed to delete message"
                }
        }
    }

    private companion object {
        const val TAG = "ChatThreadVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
