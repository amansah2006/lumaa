package com.example

import com.example.data.EditorialShowcase
import com.example.data.ImageUtils
import com.example.data.MediaFilter
import com.example.data.Post
import com.example.data.Story
import com.example.ui.components.formatCompactCount
import com.example.ui.components.relativeTimeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumaUnitTests {

    @Test
    fun `MediaFilter fromId falls back to ORIGINAL for unknown ids`() {
        assertEquals(MediaFilter.WARM, MediaFilter.fromId("warm"))
        assertEquals(MediaFilter.NOIR, MediaFilter.fromId("noir"))
        assertEquals(MediaFilter.ORIGINAL, MediaFilter.fromId("nonexistent"))
    }

    @Test
    fun `colorMatrixValues interpolates cleanly between identity and target`() {
        val zeroIntensity = ImageUtils.colorMatrixValues(MediaFilter.WARM, 0f)
        val fullIdentity = ImageUtils.colorMatrixValues(MediaFilter.ORIGINAL, 1f)
        assertEquals(fullIdentity.toList(), zeroIntensity.toList())

        val halfWarm = ImageUtils.colorMatrixValues(MediaFilter.WARM, 0.5f)
        assertEquals(1.04f, halfWarm[0], 0.001f)
        assertEquals(7f, halfWarm[4], 0.001f)
    }

    @Test
    fun `EditorialShowcase curated posts and stories have valid drawable keys and showcase flags`() {
        assertTrue(EditorialShowcase.curatedPosts.isNotEmpty())
        assertTrue(EditorialShowcase.curatedStories.isNotEmpty())
        EditorialShowcase.curatedPosts.forEach { post ->
            assertTrue(post.isShowcase)
            assertNotNull(EditorialShowcase.drawableForTemplate(post.templateKey))
        }
        EditorialShowcase.curatedStories.forEach { story ->
            assertTrue(story.isShowcase)
            assertNotNull(EditorialShowcase.drawableForTemplate(story.templateKey))
        }
        assertFalse(Post(id = "user_post_1").isShowcase)
        assertFalse(Story(id = "user_story_1").isShowcase)
    }

    @Test
    fun `formatCompactCount formats thousands and millions cleanly`() {
        assertEquals("0", formatCompactCount(0L))
        assertEquals("999", formatCompactCount(999L))
        assertEquals("1.5K", formatCompactCount(1500L))
        assertEquals("2.0M", formatCompactCount(2_000_000L))
    }

    @Test
    fun `relativeTimeLabel handles null and recent timestamps`() {
        assertEquals("Just now", relativeTimeLabel(null))
        val now = System.currentTimeMillis()
        assertEquals("Just now", relativeTimeLabel(now - 10_000L))
        assertEquals("5m", relativeTimeLabel(now - 5 * 60_000L))
        assertEquals("3h", relativeTimeLabel(now - 3 * 3_600_000L))
    }

    @Test
    fun `decodeBase64Image returns null on blank or invalid strings`() {
        assertNull(ImageUtils.decodeBase64Image(null))
        assertNull(ImageUtils.decodeBase64Image(""))
        assertNull(ImageUtils.getCachedBase64Image("   "))
    }
}
