package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.MessageType
import com.example.data.UiState
import com.example.data.UserDirectoryEntry
import com.example.ui.ChatThreadViewModel
import com.example.ui.components.GroupAvatar
import com.example.ui.components.PulseAvatar
import com.example.ui.components.formatBubbleTime
import com.example.ui.theme.PulseBluePrimary
import com.example.ui.theme.PulseCyanAccent
import com.example.ui.theme.PulseOnlineGreen

private val QuickReactions = listOf("❤️", "😂", "😮", "😢", "👍", "🔥")
private val QuickStickers = listOf("👋", "❤️", "😂", "🔥", "🎉", "👍")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    viewModel: ChatThreadViewModel,
    ownProfile: UserDirectoryEntry,
    people: List<UserDirectoryEntry>,
    showBackButton: Boolean,
    applyBottomNavInsets: Boolean,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val conversation by viewModel.conversation.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val threadError by viewModel.threadError.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()

    var messageText by remember { mutableStateOf("") }
    var showStickerTray by remember { mutableStateOf(false) }
    var selectedMessageForActions by remember { mutableStateOf<ChatMessage?>(null) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    val directoryByUid = remember(people) { people.associateBy { it.uid } }
    val peerUid = conversation?.peerUid(viewModel.currentUserId)
    val peerOnline = peerUid?.let { directoryByUid[it]?.online } ?: false

    LaunchedEffect(conversation) {
        conversation?.let { viewModel.markAsRead(it) }
    }

    LaunchedEffect(threadError) {
        val msg = threadError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearError()
    }

    val messagesList = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messagesList.size) {
        if (messagesList.isNotEmpty()) {
            listState.animateScrollToItem(messagesList.lastIndex)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Surface(
                tonalElevation = 2.dp,
                shadowElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                TopAppBar(
                    modifier = if (showBackButton) Modifier.statusBarsPadding() else Modifier,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        if (showBackButton) {
                            IconButton(
                                onClick = onBackClick,
                                modifier = Modifier.testTag("chat_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to chats"
                                )
                            }
                        }
                    },
                    title = {
                        val conv = conversation
                        val title = conv?.displayTitle(viewModel.currentUserId) ?: "Chat"
                        val subtitle = when {
                            conv == null -> "Connecting…"
                            conv.groupChat -> stringResource(
                                R.string.group_members_count,
                                conv.participantUids.size
                            )
                            peerOnline -> stringResource(R.string.active_status)
                            else -> stringResource(R.string.offline_status)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (conv?.groupChat == true) {
                                val names = conv.participantNames.entries
                                    .filter { it.key != viewModel.currentUserId }
                                    .map { it.value }
                                GroupAvatar(participantNames = names, size = 40.dp)
                            } else {
                                PulseAvatar(
                                    name = title,
                                    photoUrl = conv?.peerPhotoUrl(viewModel.currentUserId),
                                    online = peerOnline,
                                    showStatusDot = true,
                                    size = 40.dp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (peerOnline && conv?.groupChat == false) {
                                        PulseOnlineGreen
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.sendTextMessage(
                                    text = "👋",
                                    sender = ownProfile,
                                    type = MessageType.WAVE
                                )
                            },
                            enabled = conversation != null && !isSending,
                            modifier = Modifier.testTag("quick_wave_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WavingHand,
                                contentDescription = stringResource(R.string.send_wave),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (applyBottomNavInsets) Modifier.navigationBarsPadding() else Modifier)
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val state = messagesState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is UiState.Success -> {
                        val messages = state.data
                        if (messages.isEmpty()) {
                            EmptyThreadPlaceholder(
                                title = conversation?.displayTitle(viewModel.currentUserId) ?: "PulseChat",
                                onWaveClick = {
                                    viewModel.sendTextMessage(
                                        text = "👋",
                                        sender = ownProfile,
                                        type = MessageType.WAVE
                                    )
                                }
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(
                                    items = messages,
                                    key = { _, msg -> msg.id.ifBlank { "${msg.senderId}_${msg.createdAt?.nanoseconds}" } }
                                ) { index, msg ->
                                    val prev = messages.getOrNull(index - 1)
                                    val next = messages.getOrNull(index + 1)
                                    val isMe = msg.senderId == viewModel.currentUserId
                                    val samePrev = prev?.senderId == msg.senderId
                                    val sameNext = next?.senderId == msg.senderId

                                    MessageBubbleItem(
                                        message = msg,
                                        isMe = isMe,
                                        isGroupChat = conversation?.groupChat == true,
                                        showAvatar = !isMe && !sameNext,
                                        showSenderName = !isMe && conversation?.groupChat == true && !samePrev,
                                        roundTop = !samePrev,
                                        roundBottom = !sameNext,
                                        onTapOrLongPress = { selectedMessageForActions = msg },
                                        onReactionChipClick = { emoji ->
                                            viewModel.toggleReaction(msg, emoji)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reply quote banner
            AnimatedVisibility(visible = replyingTo != null) {
                replyingTo?.let { reply ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.replying_to, reply.senderName),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = reply.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.clearReply() },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cancel_reply),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick sticker bar
            AnimatedVisibility(visible = showStickerTray) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(QuickStickers) { _, sticker ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 1.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        viewModel.sendTextMessage(
                                            text = sticker,
                                            sender = ownProfile,
                                            type = MessageType.STICKER
                                        )
                                        showStickerTray = false
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = sticker, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Message Composer
            Surface(
                tonalElevation = 1.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(
                        onClick = { showStickerTray = !showStickerTray },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("toggle_stickers_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mood,
                            contentDescription = "Quick reactions and stickers",
                            tint = if (showStickerTray) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (messageText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.message_input_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = messageText,
                                onValueChange = { if (it.length <= 2000) messageText = it },
                                maxLines = 5,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("message_input")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val hasText = messageText.isNotBlank()
                    IconButton(
                        onClick = {
                            if (hasText) {
                                val textToSend = messageText
                                messageText = ""
                                viewModel.sendTextMessage(
                                    text = textToSend,
                                    sender = ownProfile,
                                    type = MessageType.TEXT
                                )
                            } else {
                                viewModel.sendTextMessage(
                                    text = "👍",
                                    sender = ownProfile,
                                    type = MessageType.STICKER
                                )
                            }
                        },
                        enabled = conversation != null && !isSending,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasText) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                            .testTag("send_message_button")
                    ) {
                        Icon(
                            imageVector = if (hasText) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.ThumbUp,
                            contentDescription = if (hasText) stringResource(R.string.send_message) else "Send thumbs up",
                            tint = if (hasText) Color.White else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    // Message Action & Reaction Sheet
    selectedMessageForActions?.let { targetMsg ->
        ModalBottomSheet(
            onDismissRequest = { selectedMessageForActions = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickReactions.forEach { emoji ->
                        val isActive = targetMsg.reactions[viewModel.currentUserId] == emoji
                        Surface(
                            shape = CircleShape,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.toggleReaction(targetMsg, emoji)
                                    selectedMessageForActions = null
                                }
                                .testTag("react_emoji_$emoji")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                ListItem(
                    headlineContent = { Text("Reply") },
                    leadingContent = {
                        Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null)
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            viewModel.startReply(targetMsg)
                            selectedMessageForActions = null
                        }
                        .testTag("reply_message_action")
                )

                if (targetMsg.senderId == viewModel.currentUserId && targetMsg.id.isNotBlank()) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = "Unsend message",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                viewModel.deleteMessage(targetMsg.id)
                                selectedMessageForActions = null
                            }
                            .testTag("delete_message_action")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    isMe: Boolean,
    isGroupChat: Boolean,
    showAvatar: Boolean,
    showSenderName: Boolean,
    roundTop: Boolean,
    roundBottom: Boolean,
    onTapOrLongPress: () -> Unit,
    onReactionChipClick: (String) -> Unit
) {
    val isExpressive = message.parsedType == MessageType.WAVE || message.parsedType == MessageType.STICKER
    val bubbleShape = RoundedCornerShape(
        topStart = if (!isMe && !roundTop) 6.dp else 20.dp,
        bottomStart = if (!isMe && !roundBottom) 6.dp else 20.dp,
        topEnd = if (isMe && !roundTop) 6.dp else 20.dp,
        bottomEnd = if (isMe && !roundBottom) 6.dp else 20.dp
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (roundTop) 6.dp else 1.dp),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        if (showSenderName) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 42.dp, bottom = 2.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isMe) {
                if (showAvatar) {
                    PulseAvatar(
                        name = message.senderName,
                        photoUrl = message.senderPhotoUrl,
                        size = 30.dp
                    )
                } else {
                    Spacer(modifier = Modifier.width(30.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(
                horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
                modifier = Modifier.widthIn(max = 290.dp)
            ) {
                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(bottom = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "Replied to ${message.replyToSenderName ?: "message"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = message.replyToText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isExpressive && message.text.length <= 4) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .combinedClickable(
                                onClick = onTapOrLongPress,
                                onLongClick = onTapOrLongPress
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(text = message.text, fontSize = 42.sp)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(bubbleShape)
                            .then(
                                if (isMe) {
                                    Modifier.background(
                                        Brush.linearGradient(
                                            listOf(PulseBluePrimary, Color(0xFF0084FF))
                                        )
                                    )
                                } else {
                                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                }
                            )
                            .combinedClickable(
                                onClick = onTapOrLongPress,
                                onLongClick = onTapOrLongPress
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            val timeStr = formatBubbleTime(message.createdAt)
                            if (timeStr.isNotEmpty() && !roundBottom.not()) {
                                Text(
                                    text = timeStr,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (isMe) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Reactions pills
                if (message.reactions.isNotEmpty()) {
                    val grouped = message.reactions.values.groupingBy { it }.eachCount()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        grouped.forEach { (emoji, count) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 2.dp,
                                shadowElevation = 1.dp,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onReactionChipClick(emoji) }
                            ) {
                                Text(
                                    text = if (count > 1) "$emoji $count" else emoji,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyThreadPlaceholder(
    title: String,
    onWaveClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PulseAvatar(name = title, size = 76.dp)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "You're connected on PulseChat. Send a wave to break the ice!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onWaveClick)
                .testTag("empty_thread_wave_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "👋", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Wave hello",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
