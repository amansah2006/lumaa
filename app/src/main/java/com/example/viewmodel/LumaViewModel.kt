package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiCaptionRepository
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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LumaViewModel(
    val currentUserId: String,
    private val socialRepo: SocialRepository,
    private val aiCaptionRepo: AiCaptionRepository = AiCaptionRepository(),
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private fun unwrapFirestoreError(error: Throwable, fallback: String): UiState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        return UiState.Error(root.message ?: fallback)
    }

    val currentUserProfile: StateFlow<UiState<UserProfile?>> = socialRepo.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allCreators: StateFlow<List<UserProfile>> = socialRepo.observeAllCreators()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val postsState: StateFlow<UiState<List<Post>>> = socialRepo.observePosts()
        .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load feed")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storiesState: StateFlow<UiState<List<Story>>> = socialRepo.observeStories()
        .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load stories")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val likedPostIds: StateFlow<Set<String>> = socialRepo.observeMyLikedPostIds()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val savedPostIds: StateFlow<Set<String>> = socialRepo.observeSavedPostIds()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val followingIds: StateFlow<Set<String>> = socialRepo.observeFollowingIds()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> = socialRepo.observeNotifications()
        .map<List<NotificationItem>, UiState<List<NotificationItem>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load notifications")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = socialRepo.observeConversations()
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load conversations")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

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

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val profileInitJob: Job = viewModelScope.launch {
        socialRepo.ensureUserProfile().onFailure { e ->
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
        if (userId.isBlank() || userId == "luma_editorial") return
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
        viewModelScope.launch {
            socialRepo.deletePost(post)
                .onSuccess { _events.tryEmit("Post deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete post.") }
        }
    }

    fun toggleFollow(targetUid: String) {
        if (targetUid == currentUserId || targetUid == "luma_editorial") return
        val currentlyFollowing = targetUid in followingIds.value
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
        viewModelScope.launch {
            profileInitJob.join()
            socialRepo.addComment(post, currentProfileOrFallback(), text)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to post comment.") }
        }
    }

    fun deleteComment(post: Post, comment: Comment) {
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
        viewModelScope.launch {
            socialRepo.markStoryViewed(story)
        }
    }

    private var aiCaptionJob: Job? = null

    // --- Publishing ---
    fun publishMedia(
        bitmap: Bitmap?,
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
                profileInitJob.join()
                val profile = currentProfileOrFallback()
                val encoded = if (bitmap != null) {
                    ImageUtils.encodeToBase64(bitmap)
                } else null

                val result = if (mode == "STORY") {
                    socialRepo.createStory(profile, encoded, if (encoded == null) templateKey else null, caption)
                } else {
                    socialRepo.createPost(
                        profile = profile,
                        imageBase64 = encoded,
                        templateKey = if (encoded == null) templateKey else null,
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
            aiCaptionRepo.generateCaptions(bitmap, mood, category, locationHint)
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
            profileInitJob.join()
            val encoded = if (avatarBitmap != null) {
                ImageUtils.encodeToBase64(avatarBitmap, maxEdgePx = 320, maxBase64Chars = 220_000)
            } else null
            socialRepo.updateProfile(displayName, username, bio, encoded)
                .onSuccess {
                    _events.tryEmit("Profile updated")
                    onDone()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update profile.") }
        }
    }

    // --- Notifications ---
    fun markAllNotificationsRead(items: List<NotificationItem>) {
        viewModelScope.launch {
            socialRepo.markAllNotificationsSeen(items)
        }
    }

    // --- Direct Messages ---
    fun openConversation(otherUid: String) {
        messagesJob?.cancel()
        val convId = socialRepo.conversationIdFor(currentUserId, otherUid)
        _activeMessages.value = UiState.Loading
        messagesJob = viewModelScope.launch {
            socialRepo.observeMessages(convId)
                .catch { error -> _activeMessages.value = unwrapFirestoreError(error, "Failed to load messages") }
                .collect { msgs -> _activeMessages.value = UiState.Success(msgs) }
        }
    }

    fun sendMessage(other: UserProfile, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            profileInitJob.join()
            socialRepo.sendMessage(currentProfileOrFallback(), other, text)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Message could not be sent.") }
        }
    }

    fun toggleMessageHeart(otherUid: String, message: ChatMessage) {
        val convId = socialRepo.conversationIdFor(currentUserId, otherUid)
        viewModelScope.launch {
            socialRepo.toggleMessageLike(convId, message)
        }
    }

    fun notify(message: String) {
        _events.tryEmit(message)
    }
}
