package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Post
import com.example.ui.components.DoubleTapHeartOverlay
import com.example.ui.components.LumaAvatar
import com.example.ui.components.LumaMediaImage
import com.example.ui.components.LumaVideoPlayer
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.LumaRose

@Composable
fun ReelsScreen(
    reels: List<Post>,
    currentUserId: String,
    likedPostIds: Set<String>,
    showcaseLikedIds: Set<String>,
    savedPostIds: Set<String>,
    showcaseSavedIds: Set<String>,
    followingIds: Set<String>,
    onToggleLike: (Post) -> Unit,
    onDoubleTapLike: (Post) -> Unit,
    onOpenComments: (Post) -> Unit,
    onToggleSave: (Post) -> Unit,
    onToggleFollow: (String) -> Unit,
    onCreateReel: () -> Unit,
    onOpenCreator: (String) -> Unit,
    isScreenActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { reels.size.coerceAtLeast(1) })
    var isMuted by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (reels.isNotEmpty()) {
            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val reel = reels[page]
                val isLiked = if (reel.isShowcase) reel.id in showcaseLikedIds else reel.id in likedPostIds
                val isSaved = if (reel.isShowcase) reel.id in showcaseSavedIds else reel.id in savedPostIds
                val isFollowing = reel.authorId in followingIds
                val count = if (reel.isShowcase && isLiked) reel.likesCount + 1 else reel.likesCount

                ReelPageItem(
                    reel = reel,
                    currentUserId = currentUserId,
                    isActive = isScreenActive && pagerState.settledPage == page,
                    isMuted = isMuted,
                    isLiked = isLiked,
                    isSaved = isSaved,
                    isFollowing = isFollowing,
                    likeCount = count,
                    onToggleMute = { isMuted = !isMuted },
                    onToggleLike = { onToggleLike(reel) },
                    onDoubleTapLike = { onDoubleTapLike(reel) },
                    onOpenComments = { onOpenComments(reel) },
                    onToggleSave = { onToggleSave(reel) },
                    onToggleFollow = { onToggleFollow(reel.authorId) },
                    onOpenCreator = { onOpenCreator(reel.authorId) },
                )
            }
        }

        // Top Reels Overlay Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Reels",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            IconButton(
                onClick = onCreateReel,
                modifier = Modifier.testTag("create_reel_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoCall,
                    contentDescription = "Create a reel",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun ReelPageItem(
    reel: Post,
    currentUserId: String,
    isActive: Boolean,
    isMuted: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    likeCount: Long,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenCreator: () -> Unit,
) {
    val context = LocalContext.current
    var heartTrigger by remember { mutableIntStateOf(0) }
    val videoUrl = reel.videoUrl
    val hasVideo = !videoUrl.isNullOrBlank()

    val motion = rememberInfiniteTransition(label = "ken_burns")
    val zoom by motion.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zoom"
    )
    val spin by motion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_spin"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(reel.id, hasVideo) {
                detectTapGestures(
                    onTap = {
                        if (hasVideo) onToggleMute()
                    },
                    onDoubleTap = {
                        heartTrigger += 1
                        onDoubleTapLike()
                    }
                )
            }
    ) {
        if (!videoUrl.isNullOrBlank()) {
            LumaVideoPlayer(
                videoUri = videoUrl,
                isPlaying = isActive,
                isMuted = isMuted,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 64.dp, end = 16.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onToggleMute),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            LumaMediaImage(
                imageBase64 = reel.imageBase64,
                imageUrl = reel.imageUrl,
                templateKey = reel.templateKey,
                filterId = reel.filterId,
                contentDescription = reel.caption.ifBlank { "Reel by ${reel.authorUsername}" },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                    }
            )
        }

        // Contrast scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
        )

        DoubleTapHeartOverlay(
            triggerCount = heartTrigger,
            modifier = Modifier.align(Alignment.Center)
        )

        // Bottom Left Info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(enabled = !reel.isShowcase, onClick = onOpenCreator)
                ) {
                    LumaAvatar(
                        displayName = reel.authorUsername,
                        avatarBase64 = reel.authorAvatarBase64,
                        avatarUrl = reel.authorAvatarUrl,
                        size = 38.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = reel.authorUsername,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (!reel.isShowcase && reel.authorId != currentUserId) {
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        color = if (isFollowing) Color.White.copy(alpha = 0.2f) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleFollow)
                    ) {
                        Text(
                            text = if (isFollowing) "Following" else "Follow",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            if (reel.caption.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = reel.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = reel.audioLabel ?: "Original Ambient Audio · Luma",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Right Action Rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleLike, modifier = Modifier.testTag("reel_like_${reel.id}")) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like reel",
                        tint = if (isLiked) LumaRose else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = formatCompactCount(likeCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onOpenComments, modifier = Modifier.testTag("reel_comment_${reel.id}")) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comment on reel",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = formatCompactCount(reel.commentsCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Save reel",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            IconButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Watch @${reel.authorUsername}'s reel on Luma: ${reel.caption}")
                    }
                    runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share reel")) }
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Share reel",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .rotate(spin)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
