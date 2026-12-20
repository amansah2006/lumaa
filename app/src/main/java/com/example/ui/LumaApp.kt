package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.EditorialShowcase
import com.example.data.Post
import com.example.data.SocialRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.performSignOut
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.MessagesInboxScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.StoryViewerDialog
import com.example.viewmodel.LumaViewModel

private enum class LumaTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    EXPLORE("Explore", Icons.Rounded.Search, Icons.Outlined.Search, "nav_explore"),
    CREATE("Create", Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_create"),
    REELS("Reels", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircleOutline, "nav_reels"),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
}

private sealed interface LumaOverlay {
    data object None : LumaOverlay
    data class Create(val mode: String = "POST", val templateKey: String? = null) : LumaOverlay
    data object Notifications : LumaOverlay
    data object MessagesInbox : LumaOverlay
    data class ChatThread(val other: UserProfile) : LumaOverlay
    data class PostDetail(val post: Post) : LumaOverlay
    data class CreatorProfile(val userId: String) : LumaOverlay
}

@Composable
fun LumaApp(
    currentUserId: String,
    isDemoMode: Boolean = false,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: LumaViewModel = viewModel(
        key = "${currentUserId}_$isDemoMode",
        factory = viewModelFactory {
            initializer {
                LumaViewModel(
                    currentUserId = currentUserId,
                    socialRepo = if (isDemoMode) null else SocialRepository(context.applicationContext),
                )
            }
        }
    )

    val profileState by vm.currentUserProfile.collectAsStateWithLifecycle()
    val allCreators by vm.allCreators.collectAsStateWithLifecycle()
    val inspectedCreator by vm.inspectedCreator.collectAsStateWithLifecycle()
    val rawPostsState by vm.postsState.collectAsStateWithLifecycle()
    val storiesState by vm.storiesState.collectAsStateWithLifecycle()
    val likedPostIds by vm.likedPostIds.collectAsStateWithLifecycle()
    val showcaseLikedIds by vm.showcaseLikedIds.collectAsStateWithLifecycle()
    val savedPostIds by vm.savedPostIds.collectAsStateWithLifecycle()
    val showcaseSavedIds by vm.showcaseSavedIds.collectAsStateWithLifecycle()
    val followingIds by vm.followingIds.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val activeComments by vm.activeComments.collectAsStateWithLifecycle()
    val activeMessages by vm.activeMessages.collectAsStateWithLifecycle()
    val aiCaptionState by vm.aiCaptionState.collectAsStateWithLifecycle()
    val isPublishing by vm.isPublishing.collectAsStateWithLifecycle()
    val viewedShowcaseStories by vm.showcaseViewedStoryIds.collectAsStateWithLifecycle()

    val currentProfile = (profileState as? UiState.Success)?.data
    val creatorMap = remember(allCreators, currentProfile) {
        buildMap {
            allCreators.forEach { put(it.userId, it) }
            if (currentProfile != null) put(currentProfile.userId, currentProfile)
        }
    }
    val postsState = remember(rawPostsState, creatorMap) {
        when (val s = rawPostsState) {
            is UiState.Success -> UiState.Success(
                s.data.map { post ->
                    val creator = creatorMap[post.authorId] ?: return@map post
                    post.copy(
                        authorName = creator.displayName.ifBlank { post.authorName },
                        authorUsername = creator.username.ifBlank { post.authorUsername },
                        authorAvatarBase64 = creator.avatarBase64 ?: post.authorAvatarBase64,
                        authorAvatarUrl = creator.avatarUrl ?: post.authorAvatarUrl,
                    )
                }
            )
            else -> s
        }
    }
    val livePosts = (postsState as? UiState.Success)?.data.orEmpty()
    val allPosts = remember(livePosts) { livePosts + EditorialShowcase.curatedPosts }
    val reels = remember(allPosts) {
        val explicit = allPosts.filter { it.mediaType == "REEL" }
        if (explicit.size >= 2) explicit
        else (explicit + allPosts.filter { it.mediaType != "REEL" })
            .distinctBy { it.id }
            .take(2.coerceAtLeast(explicit.size))
    }
    val liveStories = (storiesState as? UiState.Success)?.data.orEmpty().map { story ->
        val creator = creatorMap[story.authorId] ?: return@map story
        story.copy(
            authorUsername = creator.username.ifBlank { story.authorUsername },
            authorAvatarBase64 = creator.avatarBase64 ?: story.authorAvatarBase64,
            authorAvatarUrl = creator.avatarUrl ?: story.authorAvatarUrl,
        )
    }
    val allStories = remember(liveStories) { liveStories + EditorialShowcase.curatedStories }
    val unreadNotifs = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.seen } ?: 0
    }

    var currentTabName by rememberSaveable { mutableStateOf(LumaTab.HOME.name) }
    val currentTab = LumaTab.entries.firstOrNull { it.name == currentTabName } ?: LumaTab.HOME
    val overlayStack = remember { mutableStateListOf<LumaOverlay>() }
    val overlay = overlayStack.lastOrNull() ?: LumaOverlay.None
    var commentsTarget by remember { mutableStateOf<Post?>(null) }
    var storyViewerIndex by remember { mutableStateOf<Int?>(null) }

    fun pushOverlay(next: LumaOverlay) {
        overlayStack.add(next)
    }

    fun popOverlay() {
        if (overlayStack.isNotEmpty()) {
            overlayStack.removeAt(overlayStack.lastIndex)
        }
    }

    fun openCreator(uid: String) {
        if (uid == currentUserId) {
            overlayStack.clear()
            currentTabName = LumaTab.PROFILE.name
        } else {
            vm.openCreatorProfile(uid)
            pushOverlay(LumaOverlay.CreatorProfile(uid))
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handling for secondary overlays
    BackHandler(enabled = overlayStack.isNotEmpty()) {
        if (overlay is LumaOverlay.Create) {
            vm.resetAiCaptions()
        }
        popOverlay()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp
        val isDarkReelsSurface = overlay == LumaOverlay.None && currentTab == LumaTab.REELS
        val showChrome = overlay == LumaOverlay.None
        val isPlaybackActive = overlay == LumaOverlay.None && storyViewerIndex == null && commentsTarget == null

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = if (isDarkReelsSurface) Color.Black else MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !isExpanded) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = if (isDarkReelsSurface) Color(0xFF0A0B0E) else MaterialTheme.colorScheme.surface,
                    ) {
                        LumaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tint = when {
                                isDarkReelsSurface && selected -> Color.White
                                isDarkReelsSurface -> Color.White.copy(alpha = 0.62f)
                                selected -> MaterialTheme.colorScheme.onBackground
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == LumaTab.CREATE) {
                                        pushOverlay(LumaOverlay.Create(mode = "POST"))
                                    } else {
                                        currentTabName = tab.name
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = tint,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = if (isDarkReelsSurface) Color.White.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && isExpanded) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = if (isDarkReelsSurface) Color(0xFF0A0B0E) else MaterialTheme.colorScheme.surface,
                    ) {
                        Spacer(Modifier.weight(1f))
                        LumaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == LumaTab.CREATE) {
                                        pushOverlay(LumaOverlay.Create(mode = "POST"))
                                    } else {
                                        currentTabName = tab.name
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val active = overlay) {
                        is LumaOverlay.Create -> CreatePostScreen(
                            initialMode = active.mode,
                            initialTemplateKey = active.templateKey,
                            aiCaptionState = aiCaptionState,
                            isPublishing = isPublishing,
                            onGenerateAiCaptions = vm::generateAiCaptions,
                            onResetAiCaptions = vm::resetAiCaptions,
                            onPublish = { bmp, videoUri, tpl, filterId, cap, loc, tags, cat, mode, audio ->
                                vm.publishMedia(
                                    context = context.applicationContext,
                                    bitmap = bmp,
                                    videoUri = videoUri,
                                    templateKey = tpl,
                                    filterId = filterId,
                                    caption = cap,
                                    location = loc,
                                    tags = tags,
                                    category = cat,
                                    mode = mode,
                                    audioLabel = audio,
                                ) {
                                    overlayStack.clear()
                                    currentTabName = if (mode == "REEL") LumaTab.REELS.name else LumaTab.HOME.name
                                }
                            },
                            onClose = {
                                vm.resetAiCaptions()
                                popOverlay()
                            },
                            onNotify = vm::notify,
                        )

                        is LumaOverlay.Notifications -> NotificationsScreen(
                            notificationsState = notificationsState,
                            onMarkAllRead = vm::markAllNotificationsRead,
                            onOpenCreator = { uid -> openCreator(uid) },
                            onBack = { popOverlay() }
                        )

                        is LumaOverlay.MessagesInbox -> MessagesInboxScreen(
                            currentUserId = currentUserId,
                            conversationsState = conversationsState,
                            allCreators = allCreators,
                            onOpenChat = { user ->
                                vm.openConversation(user.userId)
                                pushOverlay(LumaOverlay.ChatThread(user))
                            },
                            onBack = { popOverlay() }
                        )

                        is LumaOverlay.ChatThread -> ChatThreadScreen(
                            currentUserId = currentUserId,
                            otherUser = active.other,
                            messagesState = activeMessages,
                            onSendMessage = { text -> vm.sendMessage(active.other, text) },
                            onToggleHeart = { msg -> vm.toggleMessageHeart(active.other.userId, msg) },
                            onBack = { popOverlay() }
                        )

                        is LumaOverlay.PostDetail -> {
                            val liveMatch = allPosts.firstOrNull { it.id == active.post.id } ?: active.post
                            val liked = vm.isPostLiked(liveMatch, likedPostIds, showcaseLikedIds)
                            val saved = vm.isPostSaved(liveMatch, savedPostIds, showcaseSavedIds)
                            val count = if (liveMatch.isShowcase && liked) liveMatch.likesCount + 1 else liveMatch.likesCount
                            PostDetailScreen(
                                post = liveMatch,
                                currentUserId = currentUserId,
                                liked = liked,
                                saved = saved,
                                likeCount = count,
                                onBack = { popOverlay() },
                                onToggleLike = { vm.toggleLike(liveMatch) },
                                onDoubleTapLike = { vm.triggerDoubleTapLike(liveMatch) },
                                onOpenComments = {
                                    vm.openComments(liveMatch)
                                    commentsTarget = liveMatch
                                },
                                onToggleSave = { vm.toggleSave(liveMatch) },
                                onDelete = { vm.deletePost(liveMatch) },
                                onOpenCreator = { openCreator(liveMatch.authorId) },
                                onRemix = { pushOverlay(LumaOverlay.Create(mode = "POST", templateKey = liveMatch.templateKey)) }
                            )
                        }

                        is LumaOverlay.CreatorProfile -> {
                            val target = inspectedCreator?.takeIf { it.userId == active.userId }
                                ?: allCreators.firstOrNull { it.userId == active.userId }
                                ?: UserProfile(id = active.userId, userId = active.userId, displayName = "Luma Creator", username = "luma")
                            ProfileScreen(
                                profile = target,
                                isOwnProfile = target.userId == currentUserId,
                                isFollowing = target.userId in followingIds,
                                allPosts = allPosts,
                                savedPostIds = savedPostIds,
                                showcaseSavedIds = showcaseSavedIds,
                                onToggleFollow = { vm.toggleFollow(target.userId) },
                                onMessageUser = {
                                    vm.openConversation(target.userId)
                                    pushOverlay(LumaOverlay.ChatThread(target))
                                },
                                onSelectPost = { pushOverlay(LumaOverlay.PostDetail(it)) },
                                onEditProfile = vm::updateProfile,
                                onCreateFirstPost = { pushOverlay(LumaOverlay.Create()) },
                                onSignOut = {
                                    if (isDemoMode) onSignedOut()
                                    else performSignOut(credentialManager, scope, onSignedOut)
                                },
                                onBack = { popOverlay() }
                            )
                        }

                        LumaOverlay.None -> when (currentTab) {
                            LumaTab.HOME -> FeedScreen(
                                currentUserProfile = currentProfile,
                                currentUserId = currentUserId,
                                postsState = postsState,
                                showcasePosts = EditorialShowcase.curatedPosts,
                                stories = allStories,
                                likedPostIds = likedPostIds,
                                showcaseLikedIds = showcaseLikedIds,
                                savedPostIds = savedPostIds,
                                showcaseSavedIds = showcaseSavedIds,
                                viewedShowcaseStoryIds = viewedShowcaseStories,
                                unreadNotificationsCount = unreadNotifs,
                                onOpenNotifications = { pushOverlay(LumaOverlay.Notifications) },
                                onOpenMessages = { pushOverlay(LumaOverlay.MessagesInbox) },
                                onOpenStory = { idx -> storyViewerIndex = idx },
                                onCreateStory = { pushOverlay(LumaOverlay.Create(mode = "STORY")) },
                                onToggleLike = vm::toggleLike,
                                onDoubleTapLike = vm::triggerDoubleTapLike,
                                onOpenComments = { post ->
                                    vm.openComments(post)
                                    commentsTarget = post
                                },
                                onToggleSave = vm::toggleSave,
                                onDeletePost = vm::deletePost,
                                onOpenCreatorProfile = { uid -> openCreator(uid) },
                                onRemixShowcase = { post ->
                                    pushOverlay(LumaOverlay.Create(mode = "POST", templateKey = post.templateKey))
                                },
                                isScreenActive = isPlaybackActive,
                            )

                            LumaTab.EXPLORE -> ExploreScreen(
                                allPosts = allPosts,
                                allCreators = allCreators,
                                onSelectPost = { pushOverlay(LumaOverlay.PostDetail(it)) },
                                onOpenCreator = { uid -> openCreator(uid) }
                            )

                            LumaTab.CREATE -> Unit // Handled as overlay

                            LumaTab.REELS -> ReelsScreen(
                                reels = reels,
                                currentUserId = currentUserId,
                                likedPostIds = likedPostIds,
                                showcaseLikedIds = showcaseLikedIds,
                                savedPostIds = savedPostIds,
                                showcaseSavedIds = showcaseSavedIds,
                                followingIds = followingIds,
                                onToggleLike = vm::toggleLike,
                                onDoubleTapLike = vm::triggerDoubleTapLike,
                                onOpenComments = { post ->
                                    vm.openComments(post)
                                    commentsTarget = post
                                },
                                onToggleSave = vm::toggleSave,
                                onToggleFollow = vm::toggleFollow,
                                onCreateReel = { pushOverlay(LumaOverlay.Create(mode = "REEL")) },
                                onOpenCreator = { uid -> openCreator(uid) },
                                isScreenActive = isPlaybackActive,
                            )

                            LumaTab.PROFILE -> ProfileScreen(
                                profile = currentProfile ?: UserProfile(
                                    id = currentUserId,
                                    userId = currentUserId,
                                    displayName = "Luma Creator",
                                    username = "luma",
                                ),
                                isOwnProfile = true,
                                isFollowing = false,
                                allPosts = allPosts,
                                savedPostIds = savedPostIds,
                                showcaseSavedIds = showcaseSavedIds,
                                onToggleFollow = {},
                                onMessageUser = {},
                                onSelectPost = { pushOverlay(LumaOverlay.PostDetail(it)) },
                                onEditProfile = vm::updateProfile,
                                onCreateFirstPost = { pushOverlay(LumaOverlay.Create()) },
                                onSignOut = {
                                    if (isDemoMode) onSignedOut()
                                    else performSignOut(credentialManager, scope, onSignedOut)
                                },
                                onBack = null
                            )
                        }
                    }
                }
            }
        }
    }

    commentsTarget?.let { target ->
        val liveTarget = allPosts.firstOrNull { it.id == target.id } ?: target
        CommentsBottomSheet(
            post = liveTarget,
            currentUserId = currentUserId,
            commentsState = activeComments,
            onAddComment = { text -> vm.addComment(liveTarget, text) },
            onDeleteComment = { comment -> vm.deleteComment(liveTarget, comment) },
            onDismiss = { commentsTarget = null }
        )
    }

    storyViewerIndex?.let { startIdx ->
        StoryViewerDialog(
            stories = allStories,
            initialIndex = startIdx,
            onStoryViewed = vm::markStoryViewed,
            onDismiss = { storyViewerIndex = null }
        )
    }
}
