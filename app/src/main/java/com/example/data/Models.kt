package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarBase64: String? = null,
    val avatarUrl: String? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorName: String = "",
    val authorAvatarBase64: String? = null,
    val authorAvatarUrl: String? = null,
    val imageBase64: String? = null,
    val imageUrl: String? = null,
    val videoUrl: String? = null,
    val templateKey: String? = null,
    val filterId: String = "original",
    val caption: String = "",
    val location: String? = null,
    val tags: List<String> = emptyList(),
    val category: String = "Minimal",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val mediaType: String = "POST", // "POST" or "REEL"
    val audioLabel: String? = null,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val isShowcase: Boolean get() = id.startsWith("showcase_")
}

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatarBase64: String? = null,
    val authorAvatarUrl: String? = null,
    val text: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatarBase64: String? = null,
    val authorAvatarUrl: String? = null,
    val imageBase64: String? = null,
    val imageUrl: String? = null,
    val videoUrl: String? = null,
    val templateKey: String? = null,
    val caption: String = "",
    val viewerIds: List<String> = emptyList(),
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val isShowcase: Boolean get() = id.startsWith("showcase_story_")
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorUsername: String = "",
    val type: String = "LIKE", // LIKE, COMMENT, FOLLOW, MESSAGE
    val targetPostId: String? = null,
    val previewText: String = "",
    val seen: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantUsernames: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val text: String = "",
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class AiCaptionResult(
    val captions: List<String>,
    val hashtags: List<String>,
)

sealed interface AiCaptionUiState {
    data object Idle : AiCaptionUiState
    data object Loading : AiCaptionUiState
    data class Success(val result: AiCaptionResult) : AiCaptionUiState
    data class Error(val message: String) : AiCaptionUiState
}

enum class MediaFilter(val id: String, val label: String) {
    ORIGINAL("original", "Original"),
    WARM("warm", "Warm Glow"),
    GOLDEN("golden", "Golden"),
    FILM("film", "Film Fade"),
    NOIR("noir", "Noir"),
    COOL("cool", "Cool Mist"),
    VIVID("vivid", "Vivid");

    companion object {
        fun fromId(id: String): MediaFilter = entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

val LUMA_CATEGORIES = listOf("All", "Architecture", "Street", "Food", "Travel", "Minimal", "Nature")
val LUMA_MOODS = listOf("Minimal", "Poetic", "Witty", "Travel", "Casual")

object EditorialShowcase {
    @DrawableRes
    fun drawableForTemplate(key: String?): Int? = when (key) {
        "editorial_arch" -> R.drawable.img_editorial_arch
        "editorial_street" -> R.drawable.img_editorial_street
        "editorial_cafe" -> R.drawable.img_editorial_cafe
        "editorial_coast" -> R.drawable.img_editorial_coast
        else -> null
    }

    val featuredTemplates = listOf(
        "editorial_arch" to "Architecture",
        "editorial_street" to "Street",
        "editorial_cafe" to "Food",
        "editorial_coast" to "Travel",
    )

    val curatedPosts: List<Post> = listOf(
        Post(
            id = "showcase_arch",
            authorId = "luma_editorial",
            authorUsername = "luma.editorial",
            authorName = "Luma Editorial",
            templateKey = "editorial_arch",
            filterId = "warm",
            caption = "Sharp diagonal light across terracotta arches before the courtyard wakes up. #architecture #goldenhour #minimal",
            location = "Alentejo, Portugal",
            tags = listOf("architecture", "goldenhour", "minimal", "portra400"),
            category = "Architecture",
            likesCount = 1284,
            commentsCount = 42,
            mediaType = "POST",
        ),
        Post(
            id = "showcase_street",
            authorId = "luma_editorial",
            authorUsername = "kenji.frames",
            authorName = "Kenji Sato",
            templateKey = "editorial_street",
            filterId = "cool",
            caption = "Blue hour rain turns every quiet alley lantern into a watercolor mirror. #streetphotography #tokyo #bluehour",
            location = "Shinjuku, Tokyo",
            tags = listOf("streetphotography", "tokyo", "bluehour", "nightwalk"),
            category = "Street",
            likesCount = 2491,
            commentsCount = 87,
            mediaType = "POST",
        ),
        Post(
            id = "showcase_cafe",
            authorId = "luma_editorial",
            authorUsername = "clara.atelier",
            authorName = "Clara Moreau",
            templateKey = "editorial_cafe",
            filterId = "film",
            caption = "Slow mornings built on flaky pastry, speckled stoneware, and dappled window light. #morningritual #cafe #minimal",
            location = "Lyon, France",
            tags = listOf("morningritual", "cafe", "minimal", "slowliving"),
            category = "Food",
            likesCount = 963,
            commentsCount = 28,
            mediaType = "POST",
        ),
        Post(
            id = "showcase_coast",
            authorId = "luma_editorial",
            authorUsername = "maya.roams",
            authorName = "Maya Lin",
            templateKey = "editorial_coast",
            filterId = "golden",
            caption = "Pastel dusk drifting along the cliff road above deep sapphire coves. #travel #amalfi #sunset",
            location = "Amalfi Coast, Italy",
            tags = listOf("travel", "amalfi", "sunset", "coastline"),
            category = "Travel",
            likesCount = 3812,
            commentsCount = 119,
            mediaType = "REEL",
            audioLabel = "Sora · Saltwater Drift",
        ),
    )

    val curatedStories: List<Story> = listOf(
        Story(
            id = "showcase_story_arch",
            authorId = "luma_editorial",
            authorUsername = "luma.editorial",
            templateKey = "editorial_arch",
            caption = "Golden hour study · Archways & silence",
        ),
        Story(
            id = "showcase_story_street",
            authorId = "luma_editorial",
            authorUsername = "kenji.frames",
            templateKey = "editorial_street",
            caption = "After rain in the back alleys",
        ),
        Story(
            id = "showcase_story_cafe",
            authorId = "luma_editorial",
            authorUsername = "clara.atelier",
            templateKey = "editorial_cafe",
            caption = "Table for one this morning",
        ),
        Story(
            id = "showcase_story_coast",
            authorId = "luma_editorial",
            authorUsername = "maya.roams",
            templateKey = "editorial_coast",
            caption = "Chasing pastel horizons",
        ),
    )

    val curatedCreators: List<UserProfile> = listOf(
        UserProfile(
            id = "demo_creator_kenji",
            userId = "demo_creator_kenji",
            displayName = "Kenji Sato",
            username = "kenji.frames",
            bio = "Blue hour street frames across Tokyo.",
            followersCount = 1240L,
            followingCount = 180L,
            postsCount = 24L,
        ),
        UserProfile(
            id = "demo_creator_clara",
            userId = "demo_creator_clara",
            displayName = "Clara Moreau",
            username = "clara.atelier",
            bio = "Morning ceramics, cafe rituals, and soft daylight.",
            followersCount = 890L,
            followingCount = 210L,
            postsCount = 19L,
        ),
        UserProfile(
            id = "demo_creator_maya",
            userId = "demo_creator_maya",
            displayName = "Maya Lin",
            username = "maya.roams",
            bio = "Coastal horizons & analog travel reels.",
            followersCount = 3150L,
            followingCount = 320L,
            postsCount = 41L,
        ),
    )
}
