package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Conversation
import com.example.data.UiState
import com.example.data.UserDirectoryEntry
import com.example.ui.components.ActiveNowRail
import com.example.ui.components.GroupAvatar
import com.example.ui.components.PulseAvatar
import com.example.ui.components.SearchBarPill
import com.example.ui.components.formatMessengerTimestamp

@Composable
fun ChatsTabScreen(
    currentUserId: String,
    ownProfile: UserDirectoryEntry?,
    conversationsState: UiState<List<Conversation>>,
    people: List<UserDirectoryEntry>,
    searchQuery: String,
    selectedConversationId: String?,
    onSearchQueryChange: (String) -> Unit,
    onConversationClick: (String) -> Unit,
    onActivePersonClick: (UserDirectoryEntry) -> Unit,
    onNewChatClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val directoryByUid = remember(people) { people.associateBy { it.uid } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulseAvatar(
                    name = ownProfile?.displayName ?: "Me",
                    photoUrl = ownProfile?.photoUrl,
                    online = ownProfile?.online ?: true,
                    showStatusDot = true,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.tab_chats),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            FilledTonalIconButton(
                onClick = onNewChatClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = stringResource(R.string.new_chat),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        SearchBarPill(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = stringResource(R.string.search_chats_hint),
            testTag = "search_chats_input",
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        when (conversationsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = conversationsState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }

            is UiState.Success -> {
                val conversations = conversationsState.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (people.any { it.online } && searchQuery.isBlank()) {
                        item(key = "active_now_rail") {
                            ActiveNowRail(
                                people = people,
                                onPersonClick = onActivePersonClick,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    if (conversations.isEmpty()) {
                        item(key = "empty_chats") {
                            EmptyChatsCard(
                                hasSearch = searchQuery.isNotBlank(),
                                onStartChatClick = onNewChatClick
                            )
                        }
                    } else {
                        items(conversations, key = { it.id }) { conversation ->
                            val peerUid = conversation.peerUid(currentUserId)
                            val peerOnline = peerUid?.let { directoryByUid[it]?.online } ?: false
                            ConversationRow(
                                conversation = conversation,
                                currentUserId = currentUserId,
                                peerOnline = peerOnline,
                                isSelected = conversation.id == selectedConversationId,
                                onClick = { onConversationClick(conversation.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    currentUserId: String,
    peerOnline: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val isUnread = conversation.isUnreadFor(currentUserId)
    val title = conversation.displayTitle(currentUserId)
    val preview = remember(conversation, currentUserId) {
        when {
            conversation.lastMessageText.isBlank() -> "Say hello 👋"
            conversation.lastMessageSenderId == currentUserId -> "You: ${conversation.lastMessageText}"
            conversation.groupChat && conversation.lastMessageSenderName.isNotBlank() -> {
                "${conversation.lastMessageSenderName.split(" ").firstOrNull() ?: conversation.lastMessageSenderName}: ${conversation.lastMessageText}"
            }
            else -> conversation.lastMessageText
        }
    }
    val timeText = formatMessengerTimestamp(conversation.lastMessageAt ?: conversation.createdAt)

    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.background
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_row_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (conversation.groupChat) {
                val names = conversation.participantNames.entries
                    .filter { it.key != currentUserId }
                    .map { it.value }
                GroupAvatar(participantNames = names, size = 56.dp)
            } else {
                PulseAvatar(
                    name = title,
                    photoUrl = conversation.peerPhotoUrl(currentUserId),
                    online = peerOnline,
                    showStatusDot = true,
                    size = 56.dp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                        color = if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isUnread) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatsCard(
    hasSearch: Boolean,
    onStartChatClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_chats),
            contentDescription = "No conversations yet illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(28.dp))
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = if (hasSearch) "No matching chats" else stringResource(R.string.empty_chats_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasSearch) "Try searching by another name or message keyword." else stringResource(R.string.empty_chats_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!hasSearch) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onStartChatClick,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("start_first_chat_button")
            ) {
                Text(text = stringResource(R.string.start_first_chat))
            }
        }
    }
}
