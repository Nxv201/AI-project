package com.nxv.fundmate.core.designsystem

import androidx.compose.ui.graphics.Color
import com.nxv.fundmate.core.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletCardColorsTest {
    @Test fun everyTypeHasTwoStopsThatKeepWhiteTextReadable() {
        WalletType.entries.forEach { type ->
            val stops = walletGradient(type)
            assertEquals(2, stops.size)
            stops.forEach { assertTrue("$type $it", contrastRatio(it, Color.White) >= MIN_CONTRAST) }
        }
    }

    @Test fun typesLookDifferent() {
        assertEquals(WalletType.entries.size, WalletType.entries.map { walletGradient(it).first() }.toSet().size)
    }

    private companion object {
        const val MIN_CONTRAST = 4.5f
    }
}
