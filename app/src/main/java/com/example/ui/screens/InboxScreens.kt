package com.example.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.NotificationItem
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.LumaAvatar
import com.example.ui.components.LumaEmptyState
import com.example.ui.components.relativeTimeLabel
import com.example.ui.theme.LumaRose

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<NotificationItem>>,
    onMarkAllRead: (List<NotificationItem>) -> Unit,
    onOpenCreator: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val items = (notificationsState as? UiState.Success)?.data.orEmpty()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Activity", style = MaterialTheme.typography.titleLarge)
            }
            if (items.any { !it.seen }) {
                IconButton(onClick = { onMarkAllRead(items) }) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = "Mark all read")
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

        when (notificationsState) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is UiState.Error -> Text(
                text = notificationsState.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(20.dp)
            )

            is UiState.Success -> {
                if (items.isEmpty()) {
                    LumaEmptyState(
                        icon = Icons.Outlined.NotificationsNone,
                        title = "All caught up",
                        subtitle = "Likes, comments, new followers, and messages will appear here.",
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(items, key = { it.id }) { notif ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (!notif.seen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                        else MaterialTheme.colorScheme.background
                                    )
                                    .clickable { onOpenCreator(notif.actorId) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val badgeIcon = when (notif.type) {
                                    "LIKE" -> Icons.Rounded.Favorite
                                    "FOLLOW" -> Icons.Rounded.PersonAdd
                                    "MESSAGE" -> Icons.Outlined.MailOutline
                                    else -> Icons.Outlined.ChatBubbleOutline
                                }
                                val badgeTint = when (notif.type) {
                                    "LIKE" -> LumaRose
                                    "FOLLOW" -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(badgeTint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(badgeIcon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${notif.actorUsername} ${notif.previewText}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (!notif.seen) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Text(
                                        text = relativeTimeLabel(notif.createdAt?.toDate()?.time),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!notif.seen) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(LumaRose)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessagesInboxScreen(
    currentUserId: String,
    conversationsState: UiState<List<Conversation>>,
    allCreators: List<UserProfile>,
    onOpenChat: (UserProfile) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("messages_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Messages", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(
                onClick = { showPicker = true },
                modifier = Modifier.testTag("new_message_button")
            ) {
                Icon(Icons.Rounded.AddComment, contentDescription = "New message")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

        when (conversationsState) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is UiState.Error -> Text(
                text = conversationsState.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(20.dp)
            )

            is UiState.Success -> {
                val convs = conversationsState.data
                if (convs.isEmpty()) {
                    LumaEmptyState(
                        icon = Icons.Outlined.MailOutline,
                        title = "No messages yet",
                        subtitle = "Start a direct conversation with another Luma creator.",
                        actionLabel = "New message",
                        onAction = { showPicker = true }
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(convs, key = { it.id }) { conv ->
                            val otherUid = conv.participantUids.firstOrNull { it != currentUserId } ?: return@items
                            val otherName = conv.participantNames[otherUid] ?: "Creator"
                            val otherHandle = conv.participantUsernames[otherUid] ?: "luma"
                            val target = allCreators.firstOrNull { it.userId == otherUid }
                                ?: UserProfile(id = otherUid, userId = otherUid, displayName = otherName, username = otherHandle)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenChat(target) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LumaAvatar(
                                    displayName = otherName,
                                    avatarBase64 = target.avatarBase64,
                                    avatarUrl = target.avatarUrl,
                                    size = 50.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = otherName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = conv.lastMessageText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = relativeTimeLabel(conv.updatedAt?.toDate()?.time),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        val candidates = allCreators.filter { it.userId != currentUserId }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Start a conversation") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other signed-in creators have joined yet. Once friends sign in with Google, they will appear here.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(candidates, key = { it.userId }) { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showPicker = false
                                        onOpenChat(user)
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LumaAvatar(
                                    displayName = user.displayName,
                                    avatarBase64 = user.avatarBase64,
                                    avatarUrl = user.avatarUrl,
                                    size = 40.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "@${user.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPicker = false }) { Text("Close") }
            }
        )
    }
}

@Composable
fun ChatThreadScreen(
    currentUserId: String,
    otherUser: UserProfile,
    messagesState: UiState<List<ChatMessage>>,
    onSendMessage: (String) -> Unit,
    onToggleHeart: (ChatMessage) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            LumaAvatar(
                displayName = otherUser.displayName,
                avatarBase64 = otherUser.avatarBase64,
                avatarUrl = otherUser.avatarUrl,
                size = 36.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(otherUser.displayName, style = MaterialTheme.typography.titleSmall)
                Text(
                    "@${otherUser.username}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> Text(
                    text = messagesState.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isMine = msg.senderId == currentUserId
                            val heartedByMe = currentUserId in msg.likedBy
                            val heartCount = msg.likedBy.size
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            ) {
                                Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
                                    Surface(
                                        color = if (isMine) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 18.dp,
                                            bottomStart = if (isMine) 18.dp else 4.dp,
                                            bottomEnd = if (isMine) 4.dp else 18.dp,
                                        ),
                                        modifier = Modifier
                                            .widthIn(max = 280.dp)
                                            .clickable { onToggleHeart(msg) }
                                    ) {
                                        Text(
                                            text = msg.text,
                                            color = if (isMine) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                    if (heartCount > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Favorite,
                                                contentDescription = "Hearted message",
                                                tint = if (heartedByMe) LumaRose else LumaRose.copy(alpha = 0.72f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            if (heartCount > 1) {
                                                Spacer(Modifier.width(2.dp))
                                                Text(
                                                    text = heartCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 1000) draft = it },
                placeholder = { Text("Message @${otherUser.username}...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f).testTag("chat_message_input")
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSendMessage(draft)
                        draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier.testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send message",
                    tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
