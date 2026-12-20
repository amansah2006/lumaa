package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.EditorialShowcase
import com.example.data.ImageUtils
import com.example.data.MediaFilter
import com.example.ui.theme.LumaDisplayFont
import com.example.ui.theme.LumaRose
import com.example.ui.theme.LumaStoryGradient
import kotlinx.coroutines.delay

@Composable
fun LumaWordmark(
    modifier: Modifier = Modifier,
    fontSize: Float = 26f,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    Text(
        text = "Luma",
        modifier = modifier,
        color = color,
        fontFamily = LumaDisplayFont,
        fontWeight = FontWeight.Bold,
        fontStyle = FontStyle.Italic,
        fontSize = fontSize.sp,
        letterSpacing = (-0.5).sp,
    )
}

@Composable
fun LumaAvatar(
    displayName: String,
    avatarBase64: String? = null,
    avatarUrl: String? = null,
    size: Dp = 40.dp,
    hasStoryRing: Boolean = false,
    viewedStory: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val decoded by produceState<ImageBitmap?>(
        initialValue = ImageUtils.getCachedBase64Image(avatarBase64),
        key1 = avatarBase64
    ) {
        value = ImageUtils.decodeBase64ImageAsync(avatarBase64)
    }
    val ringWidth = if (hasStoryRing) 2.5.dp else 0.dp
    val ringPadding = if (hasStoryRing) 3.dp else 0.dp

    val ringModifier = when {
        hasStoryRing && !viewedStory -> Modifier.border(
            width = ringWidth,
            brush = Brush.linearGradient(LumaStoryGradient),
            shape = CircleShape
        )
        hasStoryRing && viewedStory -> Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            shape = CircleShape
        )
        else -> Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(ringModifier)
            .padding(ringPadding)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            decoded != null -> Image(
                bitmap = decoded!!,
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
            !avatarUrl.isNullOrBlank() -> AsyncImage(
                model = avatarUrl,
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
            else -> Text(
                text = displayName.trim().take(1).uppercase().ifBlank { "L" },
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.38f).sp,
            )
        }
    }
}

@Composable
fun LumaMediaImage(
    imageBase64: String?,
    templateKey: String?,
    filterId: String = "original",
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    imageUrl: String? = null,
) {
    val decoded by produceState<ImageBitmap?>(
        initialValue = ImageUtils.getCachedBase64Image(imageBase64),
        key1 = imageBase64
    ) {
        value = ImageUtils.decodeBase64ImageAsync(imageBase64)
    }
    val templateRes = remember(templateKey) { EditorialShowcase.drawableForTemplate(templateKey) }
    val filter = remember(filterId) { MediaFilter.fromId(filterId) }
    // Base64 uploads and Storage URLs already bake the selected filter into pixels; templates apply preview matrix
    val colorFilter = remember(templateRes, decoded, imageUrl, filter) {
        if (decoded == null && imageUrl.isNullOrBlank() && templateRes != null) {
            ImageUtils.composeColorFilter(filter, 0.85f)
        } else null
    }

    when {
        decoded != null -> Image(
            bitmap = decoded!!,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
        !imageUrl.isNullOrBlank() -> AsyncImage(
            model = imageUrl,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
        templateRes != null -> Image(
            painter = painterResource(id = templateRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            colorFilter = colorFilter,
            modifier = modifier,
        )
        else -> Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Luma",
                fontFamily = LumaDisplayFont,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
fun DoubleTapHeartOverlay(
    triggerCount: Int,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(triggerCount) {
        if (triggerCount > 0) {
            scale.snapTo(0.4f)
            alpha.snapTo(1f)
            scale.animateTo(1.25f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            scale.animateTo(1.0f, animationSpec = tween(120))
            delay(280)
            alpha.animateTo(0f, animationSpec = tween(220))
        }
    }

    if (alpha.value > 0.01f) {
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = Color.White,
            modifier = modifier
                .size(88.dp)
                .scale(scale.value)
                .alpha(alpha.value)
        )
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate - 300f, 0f),
        end = Offset(translate, 240f),
    )
    Box(modifier = modifier.clip(shape).background(brush))
}

@Composable
fun LumaEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(24.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000f)
    count >= 1_000L -> String.format("%.1fK", count / 1_000f)
    else -> count.toString()
}

fun relativeTimeLabel(timestampMillis: Long?): String {
    if (timestampMillis == null) return "Just now"
    val diffSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Just now"
        diffSec < 3600 -> "${diffSec / 60}m"
        diffSec < 86400 -> "${diffSec / 3600}h"
        diffSec < 604800 -> "${diffSec / 86400}d"
        else -> "${diffSec / 604800}w"
    }
}
