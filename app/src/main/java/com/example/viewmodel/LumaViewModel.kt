package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiCaptionRepository
import com.example.data.AiCaptionResult
import com.example.data.AiCaptionUiState
import com.example.data.ChatMessage
import com.example.data.Comment
import com.example.data.Conversation
import com.example.data.EditorialShowcase
import com.example.data.ImageUtils
import com.example.data.NotificationItem
import com.example.data.Post
import com.example.data.SocialRepository
import com.example.data.Story
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class LumaViewModel(
    val currentUserId: String,
    private val socialRepo: SocialRepository?,
    private val aiCaptionRepo: AiCaptionRepository? = if (socialRepo != null) AiCaptionRepository() else null,
) : ViewModel() {

    private val isDemoMode: Boolean get() = socialRepo == null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    // In-memory state used only when running in Offline Preview mode (without google-services.json)
    private val demoProfile = MutableStateFlow(
        UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = "Luma Explorer",
            username = "luma.preview",
            bio = "Offline preview mode · Add google-services.json to sync live.",
        )
    )
    private val demoPosts = MutableStateFlow<List<Post>>(emptyList())
    private val demoStories = MutableStateFlow<List<Story>>(emptyList())
    private val demoLikedIds = MutableStateFlow<Set<String>>(emptySet())
    private val demoSavedIds = MutableStateFlow<Set<String>>(emptySet())
    private val demoFollowingIds = MutableStateFlow<Set<String>>(emptySet())
    private val demoCommentsByPost = MutableStateFlow<Map<String, List<Comment>>>(emptyMap())
    private val demoNotifications = MutableStateFlow(
        listOf(
            NotificationItem(
                id = "demo_notif_1",
                recipientId = currentUserId,
                actorId = "demo_creator_kenji",
                actorUsername = "kenji.frames",
                type = "FOLLOW",
                previewText = "welcomed you to Luma offline preview",
                seen = false,
                createdAt = Timestamp.now(),
            )
        )
    )
    private val demoConversations = MutableStateFlow<List<Conversation>>(emptyList())
    private val demoMessagesByConv = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())

    private fun unwrapFirestoreError(error: Throwable, fallback: String): UiState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        return UiState.Error(root.message ?: fallback)
    }

    val currentUserProfile: StateFlow<UiState<UserProfile?>> =
        if (socialRepo == null) {
            demoProfile.map<UserProfile, UiState<UserProfile?>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(demoProfile.value))
        } else {
            socialRepo.observeProfile(currentUserId)
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError(it, "Failed to load profile")) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    val allCreators: StateFlow<List<UserProfile>> =
        if (socialRepo == null) {
            demoProfile.map { listOf(it) + EditorialShowcase.curatedCreators }
                .stateIn(viewModelScope, SharingStarted.Eagerly, listOf(demoProfile.value) + EditorialShowcase.curatedCreators)
        } else {
            socialRepo.observeAllCreators()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        }

    val postsState: StateFlow<UiState<List<Post>>> =
        if (socialRepo == null) {
            demoPosts.map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        } else {
            socialRepo.observePosts()
                .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError(it, "Failed to load feed")) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    val storiesState: StateFlow<UiState<List<Story>>> =
        if (socialRepo == null) {
            demoStories.map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        } else {
            socialRepo.observeStories()
                .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError(it, "Failed to load stories")) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    val likedPostIds: StateFlow<Set<String>> =
        if (socialRepo == null) {
            demoLikedIds
        } else {
            socialRepo.observeMyLikedPostIds()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(emptySet())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())
        }

    val savedPostIds: StateFlow<Set<String>> =
        if (socialRepo == null) {
            demoSavedIds
        } else {
            socialRepo.observeSavedPostIds()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(emptySet())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())
        }

    val followingIds: StateFlow<Set<String>> =
        if (socialRepo == null) {
            demoFollowingIds
        } else {
            socialRepo.observeFollowingIds()
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(emptySet())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())
        }

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        if (socialRepo == null) {
            demoNotifications.map<List<NotificationItem>, UiState<List<NotificationItem>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(demoNotifications.value))
        } else {
            socialRepo.observeNotifications()
                .map<List<NotificationItem>, UiState<List<NotificationItem>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError(it, "Failed to load notifications")) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        if (socialRepo == null) {
            demoConversations.map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Success(emptyList()))
        } else {
            socialRepo.observeConversations()
                .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError(it, "Failed to load conversations")) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        }

    // Local interaction state for read-only curated Editorial Showcase cards
    private val _showcaseLikedIds = MutableStateFlow<Set<String>>(emptySet())
    val showcaseLikedIds: StateFlow<Set<String>> = _showcaseLikedIds.asStateFlow()

    private val _showcaseSavedIds = MutableStateFlow<Set<String>>(emptySet())
    val showcaseSavedIds: StateFlow<Set<String>> = _showcaseSavedIds.asStateFlow()

    private val _showcaseViewedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val showcaseViewedStoryIds: StateFlow<Set<String>> = _showcaseViewedStoryIds.asStateFlow()

    // Inspected creator profile state (avoids 50-user list cap miss)
    private val _inspectedCreator = MutableStateFlow<UserProfile?>(null)
    val inspectedCreator: StateFlow<UserProfile?> = _inspectedCreator.asStateFlow()
    private var creatorJob: Job? = null

    // Comments modal state
    private val _activeComments = MutableStateFlow<UiState<List<Comment>>>(UiState.Success(emptyList()))
    val activeComments: StateFlow<UiState<List<Comment>>> = _activeComments.asStateFlow()
    private var commentsJob: Job? = null

    // Active chat thread state
    private val _activeMessages = MutableStateFlow<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
    val activeMessages: StateFlow<UiState<List<ChatMessage>>> = _activeMessages.asStateFlow()
    private var messagesJob: Job? = null

    // AI Caption state
    private val _aiCaptionState = MutableStateFlow<AiCaptionUiState>(AiCaptionUiState.Idle)
    val aiCaptionState: StateFlow<AiCaptionUiState> = _aiCaptionState.asStateFlow()
    private var aiCaptionJob: Job? = null

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val profileInitJob: Job = viewModelScope.launch {
        socialRepo?.ensureUserProfile()?.onFailure { e ->
            _events.tryEmit(e.localizedMessage ?: "Could not initialize your profile.")
        }
    }

    private fun currentProfileOrFallback(): UserProfile {
        val state = currentUserProfile.value
        return if (state is UiState.Success && state.data != null) state.data
        else UserProfile(id = currentUserId, userId = currentUserId, displayName = "Luma Creator", username = "luma")
    }

    fun openCreatorProfile(userId: String) {
        creatorJob?.cancel()
        val cached = allCreators.value.firstOrNull { it.userId == userId }
        _inspectedCreator.value = cached
        if (socialRepo == null || userId.isBlank() || userId == "luma_editorial") return
        creatorJob = viewModelScope.launch {
            socialRepo.observeProfile(userId)
                .catch { /* keep cached or fallback */ }
                .collect { profile ->
                    if (profile != null) {
                        _inspectedCreator.value = profile
                    }
                }
        }
    }

    fun combinedPosts(): List<Post> {
        val live = (postsState.value as? UiState.Success)?.data.orEmpty()
        return live + EditorialShowcase.curatedPosts
    }

    fun isPostLiked(post: Post, liveLikes: Set<String>, showcaseLikes: Set<String>): Boolean =
        if (post.isShowcase) post.id in showcaseLikes else post.id in liveLikes

    fun isPostSaved(post: Post, liveSaved: Set<String>, showcaseSaved: Set<String>): Boolean =
        if (post.isShowcase) post.id in showcaseSaved else post.id in liveSaved

    fun toggleLike(post: Post) {
        if (post.isShowcase) {
            val cur = _showcaseLikedIds.value
            _showcaseLikedIds.value = if (post.id in cur) cur - post.id else cur + post.id
            return
        }
        val currentlyLiked = post.id in likedPostIds.value
        if (socialRepo == null) {
            demoLikedIds.value = if (currentlyLiked) demoLikedIds.value - post.id else demoLikedIds.value + post.id
            demoPosts.value = demoPosts.value.map {
                if (it.id == post.id) {
                    val next = if (currentlyLiked) (it.likesCount - 1L).coerceAtLeast(0L) else it.likesCount + 1L
                    it.copy(likesCount = next)
                } else it
            }
            return
        }
        viewModelScope.launch {
            profileInitJob.join()
            socialRepo.toggleLike(post, currentProfileOrFallback(), currentlyLiked)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Couldn't update like.") }
        }
    }

    fun triggerDoubleTapLike(post: Post) {
        val alreadyLiked = isPostLiked(post, likedPostIds.value, _showcaseLikedIds.value)
        if (!alreadyLiked) toggleLike(post)
    }

    fun toggleSave(post: Post) {
        if (post.isShowcase) {
            val cur = _showcaseSavedIds.value
            val willSave = post.id !in cur
            _showcaseSavedIds.value = if (willSave) cur + post.id else cur - post.id
            _events.tryEmit(if (willSave) "Saved to your collection" else "Removed from saved")
            return
        }
        val currentlySaved = post.id in savedPostIds.value
        if (socialRepo == null) {
            demoSavedIds.value = if (currentlySaved) demoSavedIds.value - post.id else demoSavedIds.value + post.id
            _events.tryEmit(if (!currentlySaved) "Saved to your collection" else "Removed from saved")
            return
        }
        viewModelScope.launch {
            socialRepo.toggleSavePost(post.id, currentlySaved)
                .onSuccess {
                    _events.tryEmit(if (!currentlySaved) "Saved to your collection" else "Removed from saved")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Couldn't update saved item.") }
        }
    }

    fun deletePost(post: Post) {
        if (post.isShowcase) return
        if (socialRepo == null) {
            demoPosts.value = demoPosts.value.filterNot { it.id == post.id }
            demoProfile.value = demoProfile.value.copy(
                postsCount = (demoProfile.value.postsCount - 1L).coerceAtLeast(0L)
            )
            _events.tryEmit("Post deleted")
            return
        }
        viewModelScope.launch {
            socialRepo.deletePost(post)
                .onSuccess { _events.tryEmit("Post deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete post.") }
        }
    }

    fun toggleFollow(targetUid: String) {
        if (targetUid == currentUserId || targetUid == "luma_editorial") return
        val currentlyFollowing = targetUid in followingIds.value
        if (socialRepo == null) {
            demoFollowingIds.value = if (currentlyFollowing) demoFollowingIds.value - targetUid else demoFollowingIds.value + targetUid
            _events.tryEmit(if (!currentlyFollowing) "Following" else "Unfollowed")
            return
        }
        viewModelScope.launch {
            profileInitJob.join()
            socialRepo.toggleFollow(targetUid, currentProfileOrFallback(), currentlyFollowing)
                .onSuccess {
                    _events.tryEmit(if (!currentlyFollowing) "Following" else "Unfollowed")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update follow.") }
        }
    }

    // --- Comments ---
    fun openComments(post: Post) {
        commentsJob?.cancel()
        if (post.isShowcase) {
            _activeComments.value = UiState.Success(emptyList())
            return
        }
        if (socialRepo == null) {
            _activeComments.value = UiState.Success(demoCommentsByPost.value[post.id].orEmpty())
            return
        }
        _activeComments.value = UiState.Loading
        commentsJob = viewModelScope.launch {
            socialRepo.observeComments(post.id)
                .catch { error -> _activeComments.value = unwrapFirestoreError(error, "Failed to load comments") }
                .collect { list -> _activeComments.value = UiState.Success(list) }
        }
    }

    fun addComment(post: Post, text: String) {
        if (post.isShowcase) {
            _events.tryEmit("Create a post or remix this photo to start live comments.")
            return
        }
        if (text.isBlank()) return
        if (socialRepo == null) {
            val profile = currentProfileOrFallback()
            val comment = Comment(
                id = "c_${UUID.randomUUID()}",
                authorId = currentUserId,
                authorUsername = profile.username,
                authorAvatarBase64 = profile.avatarBase64,
                text = text.trim(),
                createdAt = Timestamp.now(),
            )
            val updated = demoCommentsByPost.value[post.id].orEmpty() + comment
            demoCommentsByPost.value = demoCommentsByPost.value + (post.id to updated)
            demoPosts.value = demoPosts.value.map {
                if (it.id == post.id) it.copy(commentsCount = it.commentsCount + 1L) else it
            }
            _activeComments.value = UiState.Success(updated)
            return
        }
        viewModelScope.launch {
            profileInitJob.join()
            socialRepo.addComment(post, currentProfileOrFallback(), text)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to post comment.") }
        }
    }

    fun deleteComment(post: Post, comment: Comment) {
        if (socialRepo == null) {
            val updated = demoCommentsByPost.value[post.id].orEmpty().filterNot { it.id == comment.id }
            demoCommentsByPost.value = demoCommentsByPost.value + (post.id to updated)
            demoPosts.value = demoPosts.value.map {
                if (it.id == post.id) it.copy(commentsCount = (it.commentsCount - 1L).coerceAtLeast(0L)) else it
            }
            _activeComments.value = UiState.Success(updated)
            return
        }
        viewModelScope.launch {
            socialRepo.deleteComment(post, comment)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete comment.") }
        }
    }

    // --- Stories ---
    fun markStoryViewed(story: Story) {
        if (story.isShowcase) {
            _showcaseViewedStoryIds.value = _showcaseViewedStoryIds.value + story.id
            return
        }
        if (socialRepo == null) {
            demoStories.value = demoStories.value.map {
                if (it.id == story.id && currentUserId !in it.viewerIds) {
                    it.copy(viewerIds = it.viewerIds + currentUserId)
                } else it
            }
            return
        }
        viewModelScope.launch {
            socialRepo.markStoryViewed(story)
        }
    }

    // --- Publishing ---
    fun publishMedia(
        context: Context? = null,
        bitmap: Bitmap?,
        videoUri: Uri? = null,
        templateKey: String?,
        filterId: String,
        caption: String,
        location: String,
        tags: List<String>,
        category: String,
        mode: String, // "POST", "REEL", "STORY"
        audioLabel: String?,
        onSuccess: () -> Unit,
    ) {
        if (_isPublishing.value) return
        viewModelScope.launch {
            _isPublishing.value = true
            try {
                if (socialRepo == null) {
                    val profile = currentProfileOrFallback()
                    val persistedVideoUrl = if (videoUri != null && context != null) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val dir = File(context.cacheDir, "demo_media").apply { mkdirs() }
                                val dest = File(dir, "reel_${UUID.randomUUID()}.mp4")
                                context.contentResolver.openInputStream(videoUri)?.use { input ->
                                    dest.outputStream().use { output -> input.copyTo(output) }
                                }
                                if (dest.exists() && dest.length() > 0L) Uri.fromFile(dest).toString() else null
                            }.getOrNull()
                        } ?: videoUri.toString()
                    } else {
                        videoUri?.toString()
                    }
                    val encoded = if (persistedVideoUrl == null && bitmap != null) {
                        ImageUtils.encodeToBase64(bitmap)
                    } else null
                    val cleanTags = tags.map { it.trim().removePrefix("#").lowercase() }
                        .filter { it.isNotEmpty() }.distinct().take(15)
                    if (mode == "STORY") {
                        val story = Story(
                            id = "demo_story_${UUID.randomUUID()}",
                            authorId = currentUserId,
                            authorUsername = profile.username,
                            authorAvatarBase64 = profile.avatarBase64,
                            imageBase64 = encoded,
                            videoUrl = persistedVideoUrl,
                            templateKey = if (encoded == null && persistedVideoUrl == null) templateKey else null,
                            caption = caption.trim(),
                            createdAt = Timestamp.now(),
                        )
                        demoStories.value = listOf(story) + demoStories.value
                    } else {
                        val post = Post(
                            id = "demo_post_${UUID.randomUUID()}",
                            authorId = currentUserId,
                            authorUsername = profile.username,
                            authorName = profile.displayName,
                            authorAvatarBase64 = profile.avatarBase64,
                            imageBase64 = encoded,
                            videoUrl = persistedVideoUrl,
                            templateKey = if (encoded == null && persistedVideoUrl == null) templateKey else null,
                            filterId = filterId,
                            caption = caption.trim(),
                            location = location.trim().takeIf { it.isNotEmpty() },
                            tags = cleanTags,
                            category = category,
                            mediaType = if (mode == "REEL") "REEL" else "POST",
                            audioLabel = if (mode == "REEL") audioLabel else null,
                            createdAt = Timestamp.now(),
                        )
                        demoPosts.value = listOf(post) + demoPosts.value
                        demoProfile.value = demoProfile.value.copy(postsCount = demoProfile.value.postsCount + 1L)
                    }
                    _events.tryEmit(
                        when (mode) {
                            "STORY" -> "Shared to your story (offline preview)"
                            "REEL" -> "Reel published (offline preview)"
                            else -> "Post shared (offline preview)"
                        }
                    )
                    resetAiCaptions()
                    onSuccess()
                    return@launch
                }

                profileInitJob.join()
                val profile = currentProfileOrFallback()

                var uploadedVideoUrl: String? = null
                if (videoUri != null) {
                    val appContext = context ?: run {
                        _events.tryEmit("Unable to read video file.")
                        return@launch
                    }
                    val uploadRes = socialRepo.uploadVideo(appContext, videoUri)
                    if (uploadRes.isFailure) {
                        _events.tryEmit(
                            uploadRes.exceptionOrNull()?.localizedMessage
                                ?: "Video upload failed."
                        )
                        return@launch
                    }
                    uploadedVideoUrl = uploadRes.getOrNull()
                }

                var uploadedImageUrl: String? = null
                var encodedBase64: String? = null
                if (uploadedVideoUrl == null && bitmap != null) {
                    if (socialRepo.isStorageAvailable()) {
                        val bytes = ImageUtils.encodeToJpegBytes(bitmap)
                        val folder = if (mode == "STORY") "stories" else "posts"
                        uploadedImageUrl = socialRepo.uploadImageIfStorageAvailable(bytes, folder)
                    }
                    if (uploadedImageUrl == null) {
                        encodedBase64 = ImageUtils.encodeToBase64(bitmap)
                    }
                }

                val hasCustomMedia = encodedBase64 != null || uploadedImageUrl != null || uploadedVideoUrl != null
                val result = if (mode == "STORY") {
                    socialRepo.createStory(
                        profile = profile,
                        imageBase64 = encodedBase64,
                        imageUrl = uploadedImageUrl,
                        videoUrl = uploadedVideoUrl,
                        templateKey = if (!hasCustomMedia) templateKey else null,
                        caption = caption,
                    )
                } else {
                    socialRepo.createPost(
                        profile = profile,
                        imageBase64 = encodedBase64,
                        imageUrl = uploadedImageUrl,
                        videoUrl = uploadedVideoUrl,
                        templateKey = if (!hasCustomMedia) templateKey else null,
                        filterId = filterId,
                        caption = caption,
                        location = location,
                        tags = tags,
                        category = category,
                        mediaType = mode,
                        audioLabel = if (mode == "REEL") audioLabel else null,
                    ).map { }
                }
                result.onSuccess {
                    val label = when (mode) {
                        "STORY" -> "Shared to your story"
                        "REEL" -> "Reel published"
                        else -> "Post shared"
                    }
                    _events.tryEmit(label)
                    resetAiCaptions()
                    onSuccess()
                }.onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not publish right now.")
                }
            } finally {
                _isPublishing.value = false
            }
        }
    }

    // --- AI Caption Studio ---
    fun generateAiCaptions(bitmap: Bitmap?, mood: String, category: String, locationHint: String) {
        aiCaptionJob?.cancel()
        aiCaptionJob = viewModelScope.launch {
            _aiCaptionState.value = AiCaptionUiState.Loading
            val repo = aiCaptionRepo
            if (repo == null) {
                val place = locationHint.trim().ifBlank { category.lowercase() }
                _aiCaptionState.value = AiCaptionUiState.Success(
                    AiCaptionResult(
                        captions = listOf(
                            "Quiet light and warm textures in $place.",
                            "Held onto this $mood frame before the moment passed.",
                            "A softer look at everyday $category details.",
                        ),
                        hashtags = listOf(
                            category.lowercase(),
                            mood.lowercase(),
                            "luma",
                            "visualdiary",
                            "goldenhour",
                            "minimal",
                            "photography",
                            "lightstudy",
                        ).distinct()
                    )
                )
                return@launch
            }
            repo.generateCaptions(bitmap, mood, category, locationHint)
                .onSuccess { _aiCaptionState.value = AiCaptionUiState.Success(it) }
                .onFailure {
                    _aiCaptionState.value = AiCaptionUiState.Error(
                        it.localizedMessage ?: "Failed to generate captions."
                    )
                }
        }
    }

    fun resetAiCaptions() {
        aiCaptionJob?.cancel()
        aiCaptionJob = null
        _aiCaptionState.value = AiCaptionUiState.Idle
    }

    // --- Profile Edit ---
    fun updateProfile(displayName: String, username: String, bio: String, avatarBitmap: Bitmap?, onDone: () -> Unit) {
        viewModelScope.launch {
            if (socialRepo == null) {
                val encoded = if (avatarBitmap != null) {
                    ImageUtils.encodeToBase64(avatarBitmap, maxEdgePx = 320, maxBase64Chars = 220_000)
                } else demoProfile.value.avatarBase64
                demoProfile.value = demoProfile.value.copy(
                    displayName = displayName.trim().take(60),
                    username = username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "").take(32),
                    bio = bio.trim().take(220),
                    avatarBase64 = encoded,
                )
                _events.tryEmit("Profile updated (offline preview)")
                onDone()
                return@launch
            }
            profileInitJob.join()
            var avatarUrl: String? = null
            var encoded: String? = null
            if (avatarBitmap != null) {
                if (socialRepo.isStorageAvailable()) {
                    avatarUrl = socialRepo.uploadImageIfStorageAvailable(
                        ImageUtils.encodeToJpegBytes(avatarBitmap, maxEdgePx = 420, quality = 84),
                        "avatars"
                    )
                }
                if (avatarUrl == null) {
                    encoded = ImageUtils.encodeToBase64(avatarBitmap, maxEdgePx = 320, maxBase64Chars = 220_000)
                }
            }
            socialRepo.updateProfile(displayName, username, bio, encoded, avatarUrl)
                .onSuccess {
                    _events.tryEmit("Profile updated")
                    onDone()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update profile.") }
        }
    }

    // --- Notifications ---
    fun markAllNotificationsRead(items: List<NotificationItem>) {
        if (socialRepo == null) {
            demoNotifications.value = demoNotifications.value.map { it.copy(seen = true) }
            return
        }
        viewModelScope.launch {
            socialRepo.markAllNotificationsSeen(items)
        }
    }

    // --- Direct Messages ---
    fun openConversation(otherUid: String) {
        messagesJob?.cancel()
        if (socialRepo == null) {
            _activeMessages.value = UiState.Success(demoMessagesByConv.value[otherUid].orEmpty())
            return
        }
        val convId = socialRepo.conversationIdFor(currentUserId, otherUid)
        _activeMessages.value = UiState.Loading
        messagesJob = viewModelScope.launch {
            socialRepo.observeMessages(convId)
                .catch { error -> _activeMessages.value = unwrapFirestoreError(error, "Failed to load messages") }
                .collect { msgs -> _activeMessages.value = UiState.Success(msgs) }
        }
    }

    fun sendMessage(other: UserProfile, text: String) {
        val cleanText = text.trim().take(1000)
        if (cleanText.isEmpty()) return
        if (socialRepo == null) {
            val me = currentProfileOrFallback()
            val msg = ChatMessage(
                id = "demo_msg_${UUID.randomUUID()}",
                senderId = currentUserId,
                participantUids = listOf(currentUserId, other.userId),
                text = cleanText,
                likedBy = emptyList(),
                createdAt = Timestamp.now(),
            )
            val updated = demoMessagesByConv.value[other.userId].orEmpty() + msg
            demoMessagesByConv.value = demoMessagesByConv.value + (other.userId to updated)
            _activeMessages.value = UiState.Success(updated)
            val conv = Conversation(
                id = "demo_conv_${other.userId}",
                participantUids = listOf(currentUserId, other.userId),
                participantNames = mapOf(currentUserId to me.displayName, other.userId to other.displayName),
                participantUsernames = mapOf(currentUserId to me.username, other.userId to other.username),
                lastMessageText = cleanText.take(500),
                lastSenderId = currentUserId,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
            demoConversations.value = listOf(conv) + demoConversations.value.filterNot { it.id == conv.id }
            return
        }
        viewModelScope.launch {
            profileInitJob.join()
            socialRepo.sendMessage(currentProfileOrFallback(), other, cleanText)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Message could not be sent.") }
        }
    }

    fun toggleMessageHeart(otherUid: String, message: ChatMessage) {
        if (socialRepo == null) {
            val list = demoMessagesByConv.value[otherUid].orEmpty().map { msg ->
                if (msg.id == message.id) {
                    val liked = if (currentUserId in msg.likedBy) msg.likedBy - currentUserId else msg.likedBy + currentUserId
                    msg.copy(likedBy = liked)
                } else msg
            }
            demoMessagesByConv.value = demoMessagesByConv.value + (otherUid to list)
            _activeMessages.value = UiState.Success(list)
            return
        }
        val convId = socialRepo.conversationIdFor(currentUserId, otherUid)
        viewModelScope.launch {
            socialRepo.toggleMessageLike(convId, message)
        }
    }

    fun notify(message: String) {
        _events.tryEmit(message)
    }
}
