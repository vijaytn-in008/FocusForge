package com.focusforge.app.enforcement

import android.content.pm.ApplicationInfo
import com.focusforge.app.data.model.AppCategoryTag
import com.focusforge.app.data.model.BlockingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase35PolicyTest {

    private val resolver = AppCategoryResolver()

    @Test
    fun `short video packages resolve to SHORT_VIDEO`() {
        assertEquals(
            AppCategoryTag.SHORT_VIDEO,
            resolver.resolve("com.google.android.youtube", ApplicationInfo.CATEGORY_VIDEO)
        )
        assertEquals(
            AppCategoryTag.SHORT_VIDEO,
            resolver.resolve("com.zhiliaoapp.musically", ApplicationInfo.CATEGORY_SOCIAL)
        )
        assertEquals(
            AppCategoryTag.SHORT_VIDEO,
            resolver.resolve("com.instagram.android", ApplicationInfo.CATEGORY_SOCIAL)
        )
    }

    @Test
    fun `game packages and CATEGORY_GAME resolve to GAMES`() {
        assertEquals(
            AppCategoryTag.GAMES,
            resolver.resolve("com.supercell.clashofclans", ApplicationInfo.CATEGORY_UNDEFINED)
        )
        assertEquals(
            AppCategoryTag.GAMES,
            resolver.resolve("com.some.unknown.game", ApplicationInfo.CATEGORY_GAME)
        )
    }

    @Test
    fun `social entertainment productivity and fallback categories resolve accurately`() {
        assertEquals(
            AppCategoryTag.SOCIAL,
            resolver.resolve("com.whatsapp", ApplicationInfo.CATEGORY_UNDEFINED)
        )
        assertEquals(
            AppCategoryTag.ENTERTAINMENT,
            resolver.resolve("com.netflix.mediaclient", ApplicationInfo.CATEGORY_UNDEFINED)
        )
        assertEquals(
            AppCategoryTag.PRODUCTIVITY,
            resolver.resolve("com.notion.id", ApplicationInfo.CATEGORY_PRODUCTIVITY)
        )
        assertEquals(
            AppCategoryTag.OTHER,
            resolver.resolve("com.example.utility", ApplicationInfo.CATEGORY_UNDEFINED)
        )
    }

    @Test
    fun `profileAllowsWeakening returns false only for STRICT`() {
        assertTrue(BlockingProfile.OFF.profileAllowsWeakening())
        assertTrue(BlockingProfile.RELAXED.profileAllowsWeakening())
        assertFalse(BlockingProfile.STRICT.profileAllowsWeakening())
    }
}
