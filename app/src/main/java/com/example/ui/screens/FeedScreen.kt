package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Post
import com.example.data.Story
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.DoubleTapHeartOverlay
import com.example.ui.components.LumaAvatar
import com.example.ui.components.LumaMediaImage
import com.example.ui.components.LumaWordmark
import com.example.ui.components.ShimmerBox
import com.example.ui.components.formatCompactCount
import com.example.ui.components.relativeTimeLabel
import com.example.ui.theme.LumaRose
import kotlin.math.abs

@Composable
fun FeedScreen(
    currentUserProfile: UserProfile?,
    currentUserId: String,
    postsState: UiState<List<Post>>,
    showcasePosts: List<Post>,
    stories: List<Story>,
    likedPostIds: Set<String>,
    showcaseLikedIds: Set<String>,
    savedPostIds: Set<String>,
    showcaseSavedIds: Set<String>,
    viewedShowcaseStoryIds: Set<String>,
    unreadNotificationsCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenStory: (Int) -> Unit,
    onCreateStory: () -> Unit,
    onToggleLike: (Post) -> Unit,
    onDoubleTapLike: (Post) -> Unit,
    onOpenComments: (Post) -> Unit,
    onToggleSave: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    onRemixShowcase: (Post) -> Unit,
    isScreenActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LumaWordmark(fontSize = 28f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FavoriteBorder,
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (unreadNotificationsCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 10.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(LumaRose)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenMessages,
                    modifier = Modifier.testTag("messages_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MailOutline,
                        contentDescription = "Direct messages",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        val livePosts = (postsState as? UiState.Success)?.data.orEmpty()
        val displayPosts = remember(livePosts, showcasePosts) { livePosts + showcasePosts }
        val videoPostIds = remember(displayPosts) {
            displayPosts.filter { !it.videoUrl.isNullOrBlank() }.map { it.id }.toSet()
        }
        val listState = rememberLazyListState()
        val activeVideoPostId by remember(listState, videoPostIds) {
            derivedStateOf {
                if (videoPostIds.isEmpty()) return@derivedStateOf null
                val info = listState.layoutInfo
                val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
                info.visibleItemsInfo
                    .filter { it.key in videoPostIds }
                    .minByOrNull { abs((it.offset + it.size / 2) - center) }
                    ?.key as? String
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Stories Tray
            item(key = "stories_tray") {
                StoriesTray(
                    currentUserProfile = currentUserProfile,
                    currentUserId = currentUserId,
                    stories = stories,
                    viewedShowcaseStoryIds = viewedShowcaseStoryIds,
                    onCreateStory = onCreateStory,
                    onOpenStory = onOpenStory,
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                    thickness = 0.8.dp
                )
            }

            if (postsState is UiState.Loading && livePosts.isEmpty()) {
                item(key = "loading_shimmer") {
                    FeedShimmerCard()
                }
            }

            if (postsState is UiState.Error) {
                item(key = "feed_error") {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = postsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            items(items = displayPosts, key = { it.id }) { post ->
                val isLiked = if (post.isShowcase) post.id in showcaseLikedIds else post.id in likedPostIds
                val isSaved = if (post.isShowcase) post.id in showcaseSavedIds else post.id in savedPostIds
                val displayLikeCount = if (post.isShowcase && isLiked) post.likesCount + 1 else post.likesCount

                PostFeedCard(
                    post = post,
                    currentUserId = currentUserId,
                    liked = isLiked,
                    saved = isSaved,
                    likeCount = displayLikeCount,
                    isVideoPlaying = isScreenActive && activeVideoPostId == post.id,
                    onToggleLike = { onToggleLike(post) },
                    onDoubleTapLike = { onDoubleTapLike(post) },
                    onOpenComments = { onOpenComments(post) },
                    onToggleSave = { onToggleSave(post) },
                    onDelete = { onDeletePost(post) },
                    onOpenCreator = { onOpenCreatorProfile(post.authorId) },
                    onRemix = { onRemixShowcase(post) },
                    modifier = Modifier.widthIn(max = 600.dp),
                )
            }
        }
    }
}

@Composable
private fun StoriesTray(
    currentUserProfile: UserProfile?,
    currentUserId: String,
    stories: List<Story>,
    viewedShowcaseStoryIds: Set<String>,
    onCreateStory: () -> Unit,
    onOpenStory: (Int) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "your_story") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(74.dp)
                    .clickable(onClick = onCreateStory)
                    .testTag("add_story_button")
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    LumaAvatar(
                        displayName = currentUserProfile?.displayName ?: "You",
                        avatarBase64 = currentUserProfile?.avatarBase64,
                        avatarUrl = currentUserProfile?.avatarUrl,
                        size = 66.dp,
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add to your story",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Your story",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        itemsIndexed(items = stories, key = { _, s -> s.id }) { index, story ->
            val viewed = if (story.isShowcase) story.id in viewedShowcaseStoryIds else currentUserId in story.viewerIds
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(74.dp)
                    .clickable { onOpenStory(index) }
                    .testTag("story_item_${story.id}")
            ) {
                LumaAvatar(
                    displayName = story.authorUsername,
                    avatarBase64 = story.authorAvatarBase64,
                    avatarUrl = story.authorAvatarUrl,
                    size = 68.dp,
                    hasStoryRing = true,
                    viewedStory = viewed,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = story.authorUsername.substringBefore("."),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (viewed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    fontWeight = if (viewed) FontWeight.Normal else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PostFeedCard(
    post: Post,
    currentUserId: String,
    liked: Boolean,
    saved: Boolean,
    likeCount: Long,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleSave: () -> Unit,
    onDelete: () -> Unit,
    onOpenCreator: () -> Unit,
    onRemix: () -> Unit,
    isVideoPlaying: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var heartTrigger by remember { mutableIntStateOf(0) }
    val heartScale by animateFloatAsState(
        targetValue = if (liked) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "like_scale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp)
    ) {
        // Creator Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = !post.isShowcase, onClick = onOpenCreator),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LumaAvatar(
                    displayName = post.authorName.ifBlank { post.authorUsername },
                    avatarBase64 = post.authorAvatarBase64,
                    avatarUrl = post.authorAvatarUrl,
                    size = 36.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.authorUsername,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (post.isShowcase) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Featured",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    if (!post.location.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = post.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("post_menu_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Post options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (post.isShowcase) {
                        DropdownMenuItem(
                            text = { Text("Create post with this photo") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRemix()
                            }
                        )
                    }
                    if (!post.isShowcase && post.authorId == currentUserId) {
                        DropdownMenuItem(
                            text = { Text("Delete post", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (saved) "Remove bookmark" else "Save post") },
                        leadingIcon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onToggleSave()
                        }
                    )
                }
            }
        }

        // Photo / Video Surface with Double-Tap Heart Burst
        var videoMuted by remember(post.id) { mutableStateOf(true) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(18.dp))
                .aspectRatio(4f / 5f)
                .pointerInput(post.id, post.videoUrl) {
                    detectTapGestures(
                        onTap = {
                            if (!post.videoUrl.isNullOrBlank()) {
                                videoMuted = !videoMuted
                            }
                        },
                        onDoubleTap = {
                            heartTrigger += 1
                            onDoubleTapLike()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (!post.videoUrl.isNullOrBlank()) {
                com.example.ui.components.LumaVideoPlayer(
                    videoUri = post.videoUrl,
                    isPlaying = isVideoPlaying,
                    isMuted = videoMuted,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LumaMediaImage(
                    imageBase64 = post.imageBase64,
                    imageUrl = post.imageUrl,
                    templateKey = post.templateKey,
                    filterId = post.filterId,
                    contentDescription = post.caption.ifBlank { "Post by ${post.authorUsername}" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            DoubleTapHeartOverlay(triggerCount = heartTrigger)
        }

        // Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier.testTag("like_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (liked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (liked) "Unlike post" else "Like post",
                    tint = if (liked) LumaRose else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.scale(heartScale)
                )
            }
            IconButton(
                onClick = onOpenComments,
                modifier = Modifier.testTag("comment_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Comments",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            IconButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "@${post.authorUsername} on Luma: ${post.caption}")
                    }
                    runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share via")) }
                },
                modifier = Modifier.testTag("share_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Share post",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.testTag("save_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (saved) "Unsave post" else "Save post",
                    tint = if (saved) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Likes, Caption & Timestamp
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "${formatCompactCount(likeCount)} likes",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (post.caption.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)) {
                            append(post.authorUsername)
                            append("  ")
                        }
                        val words = post.caption.split(" ")
                        words.forEachIndexed { idx, w ->
                            if (w.startsWith("#")) {
                                withStyle(SpanStyle(color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Medium)) {
                                    append(w)
                                }
                            } else {
                                append(w)
                            }
                            if (idx < words.lastIndex) append(" ")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val extraTags = remember(post.tags, post.caption) {
                val captionLower = post.caption.lowercase()
                post.tags
                    .map { it.trim().removePrefix("#").lowercase() }
                    .filter { it.isNotEmpty() && "#$it" !in captionLower }
                    .distinct()
            }
            if (extraTags.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = extraTags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (post.commentsCount > 0L) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "View all ${post.commentsCount} comments",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onOpenComments)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (post.isShowcase) "CURATED · ${post.category.uppercase()}" else relativeTimeLabel(post.createdAt?.toDate()?.time),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FeedShimmerCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(modifier = Modifier.size(36.dp), shape = CircleShape)
            Spacer(Modifier.width(10.dp))
            ShimmerBox(modifier = Modifier.width(140.dp).height(14.dp))
        }
        Spacer(Modifier.height(10.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 5f), shape = RoundedCornerShape(18.dp))
    }
}
