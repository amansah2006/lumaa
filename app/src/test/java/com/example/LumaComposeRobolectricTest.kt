package com.example

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.example.data.AiCaptionUiState
import com.example.data.EditorialShowcase
import com.example.data.ImageUtils
import com.example.data.MediaFilter
import com.example.data.Post
import com.example.data.Story
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.StoryViewerDialog
import com.example.ui.theme.LumaTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LumaComposeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ImageUtils encodeToBase64 and decodeBase64Image roundtrip works`() = runTest {
        val bmp = Bitmap.createBitmap(120, 90, Bitmap.Config.ARGB_8888)
        val filtered = ImageUtils.applyFilterToBitmap(bmp, MediaFilter.WARM, 0.8f)
        val encoded = ImageUtils.encodeToBase64(filtered, maxEdgePx = 120)
        assertTrue(encoded.isNotBlank())
        val decoded = ImageUtils.decodeBase64ImageAsync(encoded)
        assertNotNull(decoded)
        assertEquals(120, decoded!!.width)
        assertEquals(90, decoded.height)
    }

    @Test
    fun `CreatePostScreen disables AI caption button until media is selected`() {
        composeRule.setContent {
            LumaTheme {
                CreatePostScreen(
                    aiCaptionState = AiCaptionUiState.Idle,
                    isPublishing = false,
                    onGenerateAiCaptions = { _, _, _, _ -> },
                    onResetAiCaptions = {},
                    onPublish = { _, _, _, _, _, _, _, _, _ -> },
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("generate_ai_caption_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("publish_button").assertIsNotEnabled()

        composeRule.onNodeWithContentDescription("Sample Architecture").performClick()

        composeRule.onNodeWithTag("generate_ai_caption_button").assertIsEnabled()
        composeRule.onNodeWithTag("publish_button").assertIsEnabled()
    }

    @Test
    fun `FeedScreen renders extra AI hashtags not written inside caption`() {
        val post = Post(
            id = "live_1",
            authorId = "u1",
            authorUsername = "amansah",
            authorName = "Aman",
            templateKey = "editorial_arch",
            caption = "Quiet afternoon light",
            tags = listOf("goldenhour", "minimalism"),
            category = "Architecture",
            likesCount = 12,
        )
        composeRule.setContent {
            LumaTheme {
                FeedScreen(
                    currentUserProfile = UserProfile(id = "u1", userId = "u1", displayName = "Aman", username = "amansah"),
                    currentUserId = "u1",
                    postsState = UiState.Success(listOf(post)),
                    showcasePosts = emptyList(),
                    stories = emptyList(),
                    likedPostIds = emptySet(),
                    showcaseLikedIds = emptySet(),
                    savedPostIds = emptySet(),
                    showcaseSavedIds = emptySet(),
                    viewedShowcaseStoryIds = emptySet(),
                    unreadNotificationsCount = 0,
                    onOpenNotifications = {},
                    onOpenMessages = {},
                    onOpenStory = {},
                    onCreateStory = {},
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onOpenComments = {},
                    onToggleSave = {},
                    onDeletePost = {},
                    onOpenCreatorProfile = {},
                    onRemixShowcase = {},
                )
            }
        }

        composeRule.onNodeWithText("#goldenhour #minimalism").assertExists()
    }

    @Test
    fun `StoryViewerDialog keeps current index when stories list updates viewerIds`() {
        var stories by mutableStateOf(
            listOf(
                Story(id = "s0", authorId = "u0", authorUsername = "first", templateKey = "editorial_arch", caption = "Story Zero"),
                Story(id = "s1", authorId = "u1", authorUsername = "second", templateKey = "editorial_street", caption = "Story One"),
            )
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            LumaTheme {
                StoryViewerDialog(
                    stories = stories,
                    initialIndex = 0,
                    onStoryViewed = { viewed ->
                        stories = stories.map {
                            if (it.id == viewed.id) it.copy(viewerIds = it.viewerIds + "me") else it
                        }
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithText("@first").assertExists()
        composeRule.onNodeWithContentDescription("Story Zero").performTouchInput {
            click(Offset(width * 0.8f, height * 0.5f))
        }

        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithText("@second").assertExists()
        composeRule.onNodeWithText("Story One").assertExists()
    }

    @Test
    fun `ExploreScreen filters posts by search query`() {
        composeRule.setContent {
            LumaTheme {
                ExploreScreen(
                    allPosts = EditorialShowcase.curatedPosts,
                    allCreators = emptyList(),
                    onSelectPost = {},
                    onOpenCreator = {}
                )
            }
        }

        composeRule.onNodeWithTag("explore_tile_showcase_arch").assertExists()
        composeRule.onNodeWithTag("explore_tile_showcase_street").assertExists()

        composeRule.onNodeWithTag("explore_search_input").performTextInput("Shinjuku")

        composeRule.onNodeWithTag("explore_tile_showcase_street").assertExists()
        composeRule.onNodeWithTag("explore_tile_showcase_arch").assertDoesNotExist()
    }
}
