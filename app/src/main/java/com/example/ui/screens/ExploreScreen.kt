package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LUMA_CATEGORIES
import com.example.data.Post
import com.example.data.UserProfile
import com.example.ui.components.LumaAvatar
import com.example.ui.components.LumaEmptyState
import com.example.ui.components.LumaMediaImage

@Composable
fun ExploreScreen(
    allPosts: List<Post>,
    allCreators: List<UserProfile>,
    onSelectPost: (Post) -> Unit,
    onOpenCreator: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val filteredPosts = remember(allPosts, query, selectedCategory) {
        val q = query.trim().lowercase()
        allPosts.filter { post ->
            val catOk = selectedCategory == "All" || post.category.equals(selectedCategory, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                post.caption.lowercase().contains(q) ||
                post.authorUsername.lowercase().contains(q) ||
                post.category.lowercase().contains(q) ||
                post.location.orEmpty().lowercase().contains(q) ||
                post.tags.any { it.lowercase().contains(q) }
            catOk && queryOk
        }
    }

    val matchingCreators = remember(allCreators, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else allCreators.filter {
            it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)
        }.take(6)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Search Pill
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search photos, tags, or creators") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("explore_search_input")
        )

        // Category Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            items(LUMA_CATEGORIES) { category ->
                val selected = category == selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = { selectedCategory = category },
                    label = { Text(category) },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.onBackground,
                        selectedLabelColor = MaterialTheme.colorScheme.background,
                    ),
                    border = null,
                    modifier = Modifier.testTag("explore_chip_${category.lowercase()}")
                )
            }
        }

        if (filteredPosts.isEmpty() && matchingCreators.isEmpty()) {
            LumaEmptyState(
                icon = Icons.Rounded.SearchOff,
                title = "Nothing matched \"$query\"",
                subtitle = "Try another keyword or explore a different category.",
                actionLabel = "Reset filters",
                onAction = {
                    query = ""
                    selectedCategory = "All"
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (matchingCreators.isNotEmpty()) {
                    item(key = "matching_creators") {
                        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                            Text(
                                text = "Creators",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(matchingCreators, key = { it.userId }) { creator ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.clickable { onOpenCreator(creator.userId) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            LumaAvatar(
                                                displayName = creator.displayName,
                                                avatarBase64 = creator.avatarBase64,
                                                avatarUrl = creator.avatarUrl,
                                                size = 34.dp,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(creator.displayName, style = MaterialTheme.typography.labelLarge)
                                                Text(
                                                    "@${creator.username}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Asymmetric 3-column magazine grid rows
                val chunks = filteredPosts.chunked(3)
                items(items = chunks, key = { row -> row.joinToString("_") { it.id } }) { rowPosts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowPosts.forEach { post ->
                            ExploreGridTile(
                                post = post,
                                onClick = { onSelectPost(post) },
                                modifier = Modifier.weight(1f).aspectRatio(0.85f)
                            )
                        }
                        repeat(3 - rowPosts.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun ExploreGridTile(
    post: Post,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("explore_tile_${post.id}")
    ) {
        LumaMediaImage(
            imageBase64 = post.imageBase64,
            imageUrl = post.imageUrl,
            templateKey = post.templateKey,
            filterId = post.filterId,
            contentDescription = post.caption.ifBlank { "Explore photo" },
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (post.mediaType == "REEL" || !post.videoUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Reel",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun PostDetailScreen(
    post: Post,
    currentUserId: String,
    liked: Boolean,
    saved: Boolean,
    likeCount: Long,
    onBack: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onOpenComments: () -> Unit,
    onToggleSave: () -> Unit,
    onDelete: () -> Unit,
    onOpenCreator: () -> Unit,
    onRemix: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("post_detail_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = if (post.mediaType == "REEL") "Reel" else "Explore",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                PostFeedCard(
                    post = post,
                    currentUserId = currentUserId,
                    liked = liked,
                    saved = saved,
                    likeCount = likeCount,
                    onToggleLike = onToggleLike,
                    onDoubleTapLike = onDoubleTapLike,
                    onOpenComments = onOpenComments,
                    onToggleSave = onToggleSave,
                    onDelete = {
                        onDelete()
                        onBack()
                    },
                    onOpenCreator = onOpenCreator,
                    onRemix = onRemix,
                )
            }
        }
    }
}
