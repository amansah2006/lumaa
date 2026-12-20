package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.abs

class SocialRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun storageOrNull(): FirebaseStorage? = try {
        val bucket = db.app.options.storageBucket
        if (bucket.isNullOrBlank()) null else FirebaseStorage.getInstance(db.app)
    } catch (_: Exception) {
        null
    }

    fun isStorageAvailable(): Boolean = storageOrNull() != null

    suspend fun uploadImageIfStorageAvailable(jpegBytes: ByteArray, folder: String): String? {
        val storage = storageOrNull() ?: return null
        val uid = auth.currentUser?.uid ?: return null
        return try {
            val ref = storage.reference.child("$folder/$uid/${UUID.randomUUID()}.jpg")
            val metadata = storageMetadata { contentType = "image/jpeg" }
            ref.putBytes(jpegBytes, metadata).await()
            ref.downloadUrl.await().toString().take(1500)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uploadVideo(context: Context, videoUri: Uri): Result<String> {
        val storage = storageOrNull()
            ?: return Result.failure(
                IllegalStateException("Video upload requires Firebase Storage enabled in your Firebase project.")
            )
        return try {
            val uid = requireUserId()
            val sizeBytes = context.contentResolver.openAssetFileDescriptor(videoUri, "r")?.use { it.length } ?: -1L
            if (sizeBytes > 50L * 1024L * 1024L) {
                return Result.failure(IllegalArgumentException("Video must be 50 MB or smaller."))
            }
            val mimeType = context.contentResolver.getType(videoUri) ?: "video/mp4"
            val ext = when {
                mimeType.contains("quicktime") -> "mov"
                mimeType.contains("webm") -> "webm"
                else -> "mp4"
            }
            val ref = storage.reference.child("reels/$uid/${UUID.randomUUID()}.$ext")
            val metadata = storageMetadata { contentType = mimeType }
            ref.putFile(videoUri, metadata).await()
            Result.success(ref.downloadUrl.await().toString().take(1500))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun isUsernameTakenByOther(handle: String, ownUid: String): Boolean {
        val snap = db.collection("users")
            .whereEqualTo("username", handle)
            .limit(2)
            .get()
            .await()
        return snap.documents.any { it.id != ownUid }
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- User Profile ---
    suspend fun ensureUserProfile(): Result<UserProfile> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid)
                Result.success(existing)
            } else {
                val baseName = user.displayName?.trim().takeUnless { it.isNullOrEmpty() } ?: "Luma Creator"
                val baseHandle = (user.email?.substringBefore("@") ?: baseName)
                    .lowercase()
                    .replace(Regex("[^a-z0-9._]"), "")
                    .take(24)
                    .ifBlank { "luma_${uid.take(6).lowercase()}" }
                    .padEnd(2, '0')
                val uniqueHandle = runCatching {
                    if (isUsernameTakenByOther(baseHandle, uid)) {
                        "${baseHandle.take(25)}_${uid.take(4).lowercase()}"
                    } else {
                        baseHandle
                    }
                }.getOrDefault(baseHandle)
                val payload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("displayName", baseName.take(60))
                    put("username", uniqueHandle)
                    put("bio", "Capturing light & quiet moments on Luma.")
                    put("avatarUrl", user.photoUrl?.toString()?.take(1000))
                    put("followersCount", 0L)
                    put("followingCount", 0L)
                    put("postsCount", 0L)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.set(payload).await()
                val created = docRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = baseName, username = uniqueHandle)
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        if (userId.isBlank()) {
            emit(null); return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeAllCreators(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .whereGreaterThanOrEqualTo("username", "")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, "users", uid)
        )
    }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarBase64: String? = null,
        avatarUrl: String? = null,
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            val cleanHandle = username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "").take(32)
            val cleanBio = bio.trim().take(220)
            require(cleanName.isNotBlank()) { "Display name cannot be empty." }
            require(cleanHandle.length >= 2) { "Username must be at least 2 characters." }
            if (isUsernameTakenByOther(cleanHandle, uid)) {
                return Result.failure(IllegalArgumentException("Username @$cleanHandle is already taken."))
            }
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updates = buildMap<String, Any?> {
                put("displayName", cleanName)
                put("username", cleanHandle)
                put("bio", cleanBio)
                if (!avatarUrl.isNullOrBlank()) {
                    put("avatarUrl", avatarUrl.take(1000))
                } else if (!avatarBase64.isNullOrBlank()) {
                    put("avatarBase64", avatarBase64.take(250_000))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            ref.update(updates).await()

            // Best-effort sync on recent authored posts/stories when rules allow
            runCatching {
                val recentPosts = db.collection("posts")
                    .whereEqualTo("visibility", "PUBLIC")
                    .whereEqualTo("authorId", uid)
                    .limit(25)
                    .get()
                    .await()
                if (!recentPosts.isEmpty) {
                    val syncBatch = db.batch()
                    val postUpdates = buildMap<String, Any?> {
                        put("authorName", cleanName)
                        put("authorUsername", cleanHandle)
                        if (!avatarUrl.isNullOrBlank()) put("authorAvatarUrl", avatarUrl.take(1000))
                        else if (!avatarBase64.isNullOrBlank()) put("authorAvatarBase64", avatarBase64.take(250_000))
                    }.filterValues { it != null }
                    recentPosts.documents.forEach { syncBatch.update(it.reference, postUpdates) }
                    syncBatch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Posts & Reels ---
    fun observePosts(): Flow<List<Post>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "posts", uid)
        )
    }

    suspend fun createPost(
        profile: UserProfile,
        imageBase64: String?,
        imageUrl: String? = null,
        videoUrl: String? = null,
        templateKey: String?,
        filterId: String,
        caption: String,
        location: String,
        tags: List<String>,
        category: String,
        mediaType: String,
        audioLabel: String?,
    ): Result<String> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            require(imageBase64 != null || imageUrl != null || videoUrl != null || templateKey != null) {
                "Please select a photo or video first."
            }
            val postRef = db.collection("posts").document()
            docPath = postRef.path
            val cleanTags = tags.map { it.trim().removePrefix("#").lowercase() }
                .filter { it.isNotEmpty() }.distinct().take(15)

            val payload = buildMap<String, Any?> {
                put("authorId", uid)
                put("authorUsername", profile.username.ifBlank { "luma" }.take(32))
                put("authorName", profile.displayName.ifBlank { "Luma Creator" }.take(60))
                put("authorAvatarBase64", profile.avatarBase64?.take(250_000))
                put("authorAvatarUrl", profile.avatarUrl?.take(1000))
                put("imageBase64", imageBase64?.take(650_000))
                put("imageUrl", imageUrl?.take(1500))
                put("videoUrl", videoUrl?.take(1500))
                put("templateKey", templateKey?.take(80))
                put("filterId", filterId.take(40).ifBlank { "original" })
                put("caption", caption.trim().take(2200))
                put("location", location.trim().take(80).takeIf { it.isNotEmpty() })
                put("tags", cleanTags)
                put("category", category.take(40).ifBlank { "Minimal" })
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("mediaType", if (mediaType == "REEL") "REEL" else "POST")
                put("audioLabel", audioLabel?.trim()?.take(100)?.takeIf { it.isNotEmpty() })
                put("visibility", "PUBLIC")
                put("createdAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            val batch = db.batch()
            batch.set(postRef, payload)
            batch.update(
                db.collection("users").document(uid),
                mapOf("postsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePost(post: Post): Result<Unit> {
        val docPath = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            require(post.authorId == uid) { "You can only delete your own posts." }
            val postRef = db.collection("posts").document(post.id)
            val meRef = db.collection("users").document(uid)
            val ownLikeRef = postRef.collection("likes").document(uid)
            val ownSavedRef = meRef.collection("saved").document(post.id)

            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) return@runTransaction
                require(postSnap.getString("authorId") == uid) { "You can only delete your own posts." }
                val meSnap = tx.get(meRef)
                tx.delete(postRef)
                tx.delete(ownLikeRef)
                tx.delete(ownSavedRef)
                if (meSnap.exists()) {
                    val currentPosts = meSnap.getLong("postsCount") ?: 0L
                    if (currentPosts > 0L) {
                        tx.update(
                            meRef,
                            mapOf(
                                "postsCount" to (currentPosts - 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Likes ---
    fun observeMyLikedPostIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collectionGroup("likes")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { it.reference.parent.parent?.id }.toSet()
                }
                .logFirestoreErrors(OperationType.LIST, "likes_group", uid)
        )
    }

    suspend fun toggleLike(post: Post, actor: UserProfile, currentlyLiked: Boolean): Result<Unit> {
        val path = "posts/${post.id}/likes"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)

            db.runTransaction { tx ->
                val likeSnap = tx.get(likeRef)
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) throw IllegalStateException("Post no longer exists.")
                val currentLikes = postSnap.getLong("likesCount") ?: 0L

                if (currentlyLiked) {
                    if (!likeSnap.exists()) return@runTransaction
                    tx.delete(likeRef)
                    if (currentLikes > 0L) {
                        tx.update(postRef, "likesCount", currentLikes - 1L)
                    }
                } else {
                    if (likeSnap.exists()) return@runTransaction
                    tx.set(likeRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                    tx.update(postRef, "likesCount", currentLikes + 1L)
                    if (post.authorId != uid && !post.isShowcase) {
                        val notifRef = db.collection("users").document(post.authorId)
                            .collection("notifications").document()
                        tx.set(
                            notifRef,
                            mapOf(
                                "recipientId" to post.authorId,
                                "actorId" to uid,
                                "actorUsername" to actor.username.ifBlank { "luma" }.take(32),
                                "type" to "LIKE",
                                "targetPostId" to post.id,
                                "previewText" to if (post.mediaType == "REEL") "liked your reel" else "liked your photo",
                                "seen" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Saved Bookmarks ---
    fun observeSavedPostIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("saved")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$uid/saved", uid)
        )
    }

    suspend fun toggleSavePost(postId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/saved/$postId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("saved").document(postId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(mapOf("postId" to postId, "savedAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Comments ---
    fun observeComments(postId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun addComment(post: Post, actor: UserProfile, text: String): Result<Unit> {
        val path = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(500)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty." }
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            val payload = buildMap<String, Any?> {
                put("authorId", uid)
                put("authorUsername", actor.username.ifBlank { "luma" }.take(32))
                put("authorAvatarBase64", actor.avatarBase64?.take(250_000))
                put("authorAvatarUrl", actor.avatarUrl?.take(1000))
                put("text", cleanText)
                put("visibility", "PUBLIC")
                put("createdAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(postRef, "commentsCount", FieldValue.increment(1L))
            if (post.authorId != uid && !post.isShowcase) {
                val notifRef = db.collection("users").document(post.authorId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to post.authorId,
                        "actorId" to uid,
                        "actorUsername" to actor.username.ifBlank { "luma" }.take(32),
                        "type" to "COMMENT",
                        "targetPostId" to post.id,
                        "previewText" to "commented: ${cleanText.take(120)}",
                        "seen" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(post: Post, comment: Comment): Result<Unit> {
        val path = "posts/${post.id}/comments/${comment.id}"
        return try {
            val uid = requireUserId()
            require(comment.authorId == uid) { "You can only delete your own comments." }
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document(comment.id)

            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val commentSnap = tx.get(commentRef)
                if (!commentSnap.exists()) return@runTransaction
                require(commentSnap.getString("authorId") == uid) { "You can only delete your own comments." }
                tx.delete(commentRef)
                if (postSnap.exists()) {
                    val currentComments = postSnap.getLong("commentsCount") ?: 0L
                    if (currentComments > 0L) {
                        tx.update(postRef, "commentsCount", currentComments - 1L)
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Following ---
    fun observeFollowingIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$uid/following", uid)
        )
    }

    suspend fun toggleFollow(targetUid: String, actor: UserProfile, currentlyFollowing: Boolean): Result<Unit> {
        val path = "users/$targetUid/followers"
        return try {
            val uid = requireUserId()
            require(targetUid != uid && targetUid.isNotBlank()) { "Invalid account." }
            val meRef = db.collection("users").document(uid)
            val targetRef = db.collection("users").document(targetUid)
            val followingRef = meRef.collection("following").document(targetUid)
            val followerRef = targetRef.collection("followers").document(uid)

            db.runTransaction { tx ->
                val followingSnap = tx.get(followingRef)
                val meSnap = tx.get(meRef)
                val targetSnap = tx.get(targetRef)
                if (!targetSnap.exists()) throw IllegalStateException("Creator profile not found.")
                val myFollowing = meSnap.getLong("followingCount") ?: 0L
                val targetFollowers = targetSnap.getLong("followersCount") ?: 0L

                if (currentlyFollowing) {
                    if (!followingSnap.exists()) return@runTransaction
                    tx.delete(followingRef)
                    tx.delete(followerRef)
                    if (meSnap.exists() && myFollowing > 0L) {
                        tx.update(meRef, mapOf("followingCount" to (myFollowing - 1L), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    if (targetFollowers > 0L) {
                        tx.update(targetRef, mapOf("followersCount" to (targetFollowers - 1L), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                } else {
                    if (followingSnap.exists()) return@runTransaction
                    tx.set(followingRef, mapOf("targetUid" to targetUid, "createdAt" to FieldValue.serverTimestamp()))
                    tx.set(followerRef, mapOf("followerUid" to uid, "createdAt" to FieldValue.serverTimestamp()))
                    if (meSnap.exists()) {
                        tx.update(meRef, mapOf("followingCount" to (myFollowing + 1L), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    tx.update(targetRef, mapOf("followersCount" to (targetFollowers + 1L), "updatedAt" to FieldValue.serverTimestamp()))
                    val notifRef = targetRef.collection("notifications").document()
                    tx.set(
                        notifRef,
                        mapOf(
                            "recipientId" to targetUid,
                            "actorId" to uid,
                            "actorUsername" to actor.username.ifBlank { "luma" }.take(32),
                            "type" to "FOLLOW",
                            "previewText" to "started following you",
                            "seen" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Stories ---
    fun observeStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(40)
                .snapshots()
                .map { snap ->
                    val cutoffMs = System.currentTimeMillis() - 86_400_000L
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { story ->
                            val ts = story.createdAt?.toDate()?.time
                            ts == null || ts >= cutoffMs
                        }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "stories", uid)
        )
    }

    suspend fun createStory(
        profile: UserProfile,
        imageBase64: String?,
        imageUrl: String? = null,
        videoUrl: String? = null,
        templateKey: String?,
        caption: String,
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val ref = db.collection("stories").document()
            path = ref.path
            val payload = buildMap<String, Any?> {
                put("authorId", uid)
                put("authorUsername", profile.username.ifBlank { "luma" }.take(32))
                put("authorAvatarBase64", profile.avatarBase64?.take(250_000))
                put("authorAvatarUrl", profile.avatarUrl?.take(1000))
                put("imageBase64", imageBase64?.take(650_000))
                put("imageUrl", imageUrl?.take(1500))
                put("videoUrl", videoUrl?.take(1500))
                put("templateKey", templateKey?.take(80))
                put("caption", caption.trim().take(200))
                put("viewerIds", emptyList<String>())
                put("visibility", "PUBLIC")
                put("createdAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(story: Story): Result<Unit> {
        if (story.isShowcase) return Result.success(Unit)
        val path = "stories/${story.id}"
        return try {
            val uid = requireUserId()
            if (uid in story.viewerIds || story.viewerIds.size >= 200) return Result.success(Unit)
            db.collection("stories").document(story.id)
                .update("viewerIds", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    fun observeNotifications(): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun markAllNotificationsSeen(items: List<NotificationItem>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val unread = items.filter { !it.seen }.take(30)
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            val base = db.collection("users").document(uid).collection("notifications")
            unread.forEach { batch.update(base.document(it.id), "seen", true) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/notifications")
            Result.failure(e)
        }
    }

    // --- Direct Messages ---
    fun conversationIdFor(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        val raw = "${sorted[0]}_${sorted[1]}".replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        return if (raw.length <= 128) raw else "c_${abs(raw.hashCode().toLong())}"
    }

    fun observeConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "conversations", uid)
        )
    }

    fun observeMessages(convId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$convId/messages"
        emitAll(
            db.collection("conversations").document(convId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun sendMessage(
        me: UserProfile,
        other: UserProfile,
        text: String,
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(other.userId.isNotBlank() && other.userId != uid) {
                "Cannot send a direct message to yourself."
            }
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val convId = conversationIdFor(uid, other.userId)
            val sortedUids = listOf(uid, other.userId).sorted()
            val convRef = db.collection("conversations").document(convId)
            path = convRef.path
            val existing = convRef.get().await()
            val msgRef = convRef.collection("messages").document()

            val batch = db.batch()
            val names = mapOf(uid to me.displayName.take(60), other.userId to other.displayName.take(60))
            val handles = mapOf(uid to me.username.take(32), other.userId to other.username.take(32))

            if (!existing.exists()) {
                batch.set(
                    convRef,
                    mapOf(
                        "participantUids" to sortedUids,
                        "participantNames" to names,
                        "participantUsernames" to handles,
                        "lastMessageText" to cleanText.take(500),
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "participantNames" to names,
                        "participantUsernames" to handles,
                        "lastMessageText" to cleanText.take(500),
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.set(
                msgRef,
                mapOf(
                    "senderId" to uid,
                    "participantUids" to sortedUids,
                    "text" to cleanText,
                    "likedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            val notifRef = db.collection("users").document(other.userId)
                .collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "recipientId" to other.userId,
                    "actorId" to uid,
                    "actorUsername" to me.username.ifBlank { "luma" }.take(32),
                    "type" to "MESSAGE",
                    "previewText" to "sent a message: ${cleanText.take(100)}",
                    "seen" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMessageLike(convId: String, message: ChatMessage): Result<Unit> {
        val path = "conversations/$convId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("conversations").document(convId)
                .collection("messages").document(message.id)
            db.runTransaction { tx ->
                val snap = tx.get(msgRef)
                if (!snap.exists()) return@runTransaction
                val currentLikedBy = (snap.get("likedBy") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                val updated = if (uid in currentLikedBy) {
                    currentLikedBy - uid
                } else {
                    (currentLikedBy + uid).distinct().take(2)
                }
                tx.update(msgRef, "likedBy", updated)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
