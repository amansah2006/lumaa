package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ImageUtils
import com.example.data.Post
import com.example.data.UserProfile
import com.example.ui.components.LumaAvatar
import com.example.ui.components.LumaEmptyState
import com.example.ui.components.LumaMediaImage
import com.example.ui.components.formatCompactCount
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    profile: UserProfile,
    isOwnProfile: Boolean,
    isFollowing: Boolean,
    allPosts: List<Post>,
    savedPostIds: Set<String>,
    showcaseSavedIds: Set<String>,
    onToggleFollow: () -> Unit,
    onMessageUser: () -> Unit,
    onSelectPost: (Post) -> Unit,
    onEditProfile: (String, String, String, Bitmap?, () -> Unit) -> Unit,
    onCreateFirstPost: () -> Unit,
    onSignOut: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }

    val userPosts = remember(allPosts, profile.userId) {
        allPosts.filter { it.authorId == profile.userId && it.mediaType == "POST" }
    }
    val userReels = remember(allPosts, profile.userId) {
        allPosts.filter { it.authorId == profile.userId && it.mediaType == "REEL" }
    }
    val savedPosts = remember(allPosts, savedPostIds, showcaseSavedIds) {
        allPosts.filter { if (it.isShowcase) it.id in showcaseSavedIds else it.id in savedPostIds }
    }

    val displayed = when (selectedTab) {
        0 -> userPosts
        1 -> userReels
        else -> savedPosts
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = "@${profile.username.ifBlank { "luma" }}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (isOwnProfile) {
                IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item(key = "profile_header") {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LumaAvatar(
                            displayName = profile.displayName.ifBlank { "Luma" },
                            avatarBase64 = profile.avatarBase64,
                            avatarUrl = profile.avatarUrl,
                            size = 84.dp,
                            hasStoryRing = true,
                            viewedStory = false,
                        )
                        Spacer(Modifier.width(20.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatColumn(formatCompactCount(profile.postsCount.coerceAtLeast((userPosts.size + userReels.size).toLong())), "Posts")
                            StatColumn(formatCompactCount(profile.followersCount), "Followers")
                            StatColumn(formatCompactCount(profile.followingCount), "Following")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = profile.displayName.ifBlank { "Luma Creator" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (profile.bio.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    if (isOwnProfile) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit profile")
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onToggleFollow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("follow_toggle_button")
                            ) {
                                Text(if (isFollowing) "Following" else "Follow")
                            }
                            OutlinedButton(
                                onClick = onMessageUser,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("message_creator_button")
                            ) {
                                Text("Message")
                            }
                        }
                    }
                }
            }

            item(key = "profile_tabs") {
                val tabIcons = if (isOwnProfile) {
                    listOf(
                        Icons.Outlined.GridOn to "Posts",
                        Icons.Outlined.VideoLibrary to "Reels",
                        Icons.Outlined.BookmarkBorder to "Saved"
                    )
                } else {
                    listOf(
                        Icons.Outlined.GridOn to "Posts",
                        Icons.Outlined.VideoLibrary to "Reels"
                    )
                }
                PrimaryTabRow(selectedTabIndex = selectedTab.coerceAtMost(tabIcons.lastIndex)) {
                    tabIcons.forEachIndexed { idx, (icon, desc) ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(icon, contentDescription = desc) },
                            modifier = Modifier.testTag("profile_tab_${desc.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            if (displayed.isEmpty()) {
                item(key = "empty_grid") {
                    LumaEmptyState(
                        icon = if (selectedTab == 2) Icons.Outlined.BookmarkBorder else Icons.Outlined.PhotoLibrary,
                        title = when (selectedTab) {
                            1 -> "No reels yet"
                            2 -> "Nothing saved yet"
                            else -> "No posts yet"
                        },
                        subtitle = when (selectedTab) {
                            2 -> "Tap the bookmark icon on any post or reel to keep it here."
                            else -> if (isOwnProfile) "Share your first frame with Luma." else "No shared moments yet."
                        },
                        actionLabel = if (isOwnProfile && selectedTab != 2) "Create post" else null,
                        onAction = if (isOwnProfile && selectedTab != 2) onCreateFirstPost else null,
                    )
                }
            } else {
                val chunks = displayed.chunked(3)
                items(items = chunks, key = { row -> row.joinToString("_") { it.id } }) { rowPosts ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowPosts.forEach { post ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectPost(post) }
                            ) {
                                LumaMediaImage(
                                    imageBase64 = post.imageBase64,
                                    imageUrl = post.imageUrl,
                                    templateKey = post.templateKey,
                                    filterId = post.filterId,
                                    contentDescription = post.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (post.mediaType == "REEL" || !post.videoUrl.isNullOrBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Reel",
                                        tint = Color.White,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp)
                                    )
                                }
                            }
                        }
                        repeat(3 - rowPosts.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bio, avatarBmp ->
                onEditProfile(name, handle, bio, avatarBmp) { showEditDialog = false }
            }
        )
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Bitmap?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(profile.displayName) }
    var username by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio) }
    var newAvatar by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch { newAvatar = ImageUtils.decodeResizedBitmap(context, uri, maxEdgePx = 420) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center
                ) {
                    if (newAvatar != null) {
                        Image(
                            bitmap = remember(newAvatar) { newAvatar!!.asImageBitmap() },
                            contentDescription = "New avatar preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        LumaAvatar(
                            displayName = profile.displayName,
                            avatarBase64 = profile.avatarBase64,
                            avatarUrl = profile.avatarUrl,
                            size = 72.dp
                        )
                    }
                }
                Text(
                    text = "Tap photo to change avatar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Display name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 32) username = it.lowercase() },
                    label = { Text("Username") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 220) bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, username, bio, newAvatar) },
                enabled = name.isNotBlank() && username.trim().length >= 2
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
