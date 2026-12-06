package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.UserDirectoryEntry
import com.example.ui.theme.PulseBlueDeep
import com.example.ui.theme.PulseBluePrimary
import com.example.ui.theme.PulseCyanAccent
import com.example.ui.theme.PulseOnlineGreen
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val AvatarGradients = listOf(
    listOf(Color(0xFF0B63F6), Color(0xFF00B8F4)),
    listOf(Color(0xFF7C3AED), Color(0xFFEC4899)),
    listOf(Color(0xFF059669), Color(0xFF10B981)),
    listOf(Color(0xFFEA580C), Color(0xFFF59E0B)),
    listOf(Color(0xFF0284C7), Color(0xFF38BDF8)),
    listOf(Color(0xFFE11D48), Color(0xFFFB7185))
)

@Composable
fun PulseAvatar(
    name: String,
    photoUrl: String? = null,
    online: Boolean = false,
    showStatusDot: Boolean = false,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val gradient = remember(name) {
        val idx = abs(name.hashCode()) % AvatarGradients.size
        AvatarGradients[idx]
    }
    val initials = remember(name) {
        name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "P" }
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Text(
                    text = initials,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp
                )
            }
        }

        if (showStatusDot && online) {
            val dotSize = (size * 0.28f).coerceAtLeast(12.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(PulseOnlineGreen)
            )
        }
    }
}

@Composable
fun GroupAvatar(
    participantNames: List<String>,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val first = participantNames.getOrNull(0) ?: "G"
    val second = participantNames.getOrNull(1) ?: "C"
    Box(modifier = modifier.size(size)) {
        PulseAvatar(
            name = second,
            size = size * 0.68f,
            modifier = Modifier.align(Alignment.TopEnd)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                .clip(CircleShape)
        ) {
            PulseAvatar(
                name = first,
                size = size * 0.68f
            )
        }
    }
}

@Composable
fun SearchBarPill(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveNowRail(
    people: List<UserDirectoryEntry>,
    onPersonClick: (UserDirectoryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePeople = remember(people) { people.filter { it.online } }
    if (activePeople.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Active Now",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(activePeople, key = { it.uid }) { person ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPersonClick(person) }
                        .padding(vertical = 4.dp)
                        .testTag("active_person_${person.uid}")
                ) {
                    PulseAvatar(
                        name = person.displayName,
                        photoUrl = person.photoUrl,
                        online = true,
                        showStatusDot = true,
                        size = 54.dp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = person.displayName.split(" ").firstOrNull() ?: person.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatBottomSheet(
    people: List<UserDirectoryEntry>,
    onDismiss: () -> Unit,
    onStartDirectChat: (UserDirectoryEntry) -> Unit,
    onCreateGroupChat: (List<UserDirectoryEntry>, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isGroupMode by remember { mutableStateOf(false) }
    var groupTitle by remember { mutableStateOf("") }
    var filterQuery by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    val filtered = remember(people, filterQuery) {
        if (filterQuery.isBlank()) people
        else {
            val q = filterQuery.trim().lowercase()
            people.filter { it.displayName.lowercase().contains(q) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isGroupMode) "New Group Chat" else "New Message",
                    style = MaterialTheme.typography.titleLarge
                )
                FilterChip(
                    selected = isGroupMode,
                    onClick = {
                        isGroupMode = !isGroupMode
                        selectedUids.clear()
                    },
                    label = { Text("Group") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("toggle_group_mode_chip")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isGroupMode) {
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { if (it.length <= 80) groupTitle = it },
                    label = { Text("Group name (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_title_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            SearchBarPill(
                query = filterQuery,
                onQueryChange = { filterQuery = it },
                placeholder = "Search people…",
                testTag = "new_chat_search_input"
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (people.isEmpty()) {
                            "No other PulseChat members are discoverable yet."
                        } else {
                            "No matches found for \"$filterQuery\""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                ) {
                    items(filtered, key = { it.uid }) { person ->
                        val isSelected = person.uid in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (isGroupMode) {
                                        if (isSelected) selectedUids.remove(person.uid)
                                        else if (selectedUids.size < 19) selectedUids.add(person.uid)
                                    } else {
                                        onStartDirectChat(person)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("new_chat_person_${person.uid}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PulseAvatar(
                                name = person.displayName,
                                photoUrl = person.photoUrl,
                                online = person.online,
                                showStatusDot = true,
                                size = 46.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (person.online) "Active now" else person.bio.ifBlank { "PulseChat" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (person.online) PulseOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isGroupMode) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isSelected) "Selected" else "Not selected",
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }

            if (isGroupMode) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val selectedPeople = people.filter { it.uid in selectedUids }
                        if (selectedPeople.isNotEmpty()) {
                            onCreateGroupChat(selectedPeople, groupTitle)
                        }
                    },
                    enabled = selectedUids.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_group_button")
                ) {
                    Text(
                        text = if (selectedUids.isEmpty()) "Select people to create group"
                        else "Create Group (${selectedUids.size})"
                    )
                }
            }
        }
    }
}

fun formatMessengerTimestamp(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { time = date }
    val diffMs = System.currentTimeMillis() - date.time

    return when {
        diffMs < 60_000L -> "Just now"
        diffMs < 3_600_000L -> "${(diffMs / 60_000L).coerceAtLeast(1)}m"
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        }
        diffMs < 7L * 24 * 3_600_000L -> SimpleDateFormat("EEE", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

fun formatBubbleTime(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: return ""
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}
