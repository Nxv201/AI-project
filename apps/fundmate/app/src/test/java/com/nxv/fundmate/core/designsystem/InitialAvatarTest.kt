package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InitialAvatarTest {
    @Test fun initialOf_usesFirstLetterUpperCased() {
        assertEquals("N", initialOf("nam"))
        assertEquals("Đ", initialOf("  đức"))
        assertEquals("T", initialOf("Tôi"))
    }

    @Test fun initialOf_blankNameGivesQuestionMark() {
        assertEquals("?", initialOf(""))
        assertEquals("?", initialOf("   "))
    }

    @Test fun avatarColor_isStableAndFromThePalette() {
        listOf("Nam", "Lan", "Tôi", "Huy", "Minh", "", "Đức").forEach {
            assertEquals(avatarColor(it), avatarColor(it))
            assertTrue(avatarColor(it) in CategoryPalette)
        }
        assertEquals(avatarColor("Nam"), avatarColor(" Nam "))
    }

    @Test fun avatarContentColor_picksTheMoreReadableTextOnEveryPaletteColour() {
        CategoryPalette.forEach { background ->
            val text = avatarContentColor(background)
            val other = if (text == Color.White) Color(0xFF14201B) else Color.White
            assertTrue("$background", contrastRatio(background, text) >= contrastRatio(background, other))
            assertTrue("$background", contrastRatio(background, text) >= MIN_CONTRAST)
        }
        assertEquals(Color.White, avatarContentColor(Color(0xFF0F766E)))
    }

    @Test fun groupFundGradient_keepsWhiteTextReadable() {
        (LightGroupGradient + DarkGroupGradient).forEach {
            assertTrue("$it", contrastRatio(it, Color.White) >= HERO_CONTRAST)
        }
    }

    private companion object {
        const val MIN_CONTRAST = 3.5f
        const val HERO_CONTRAST = 4.5f
    }
}
