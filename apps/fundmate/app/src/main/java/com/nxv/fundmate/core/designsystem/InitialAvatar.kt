package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DefaultInitialSize = 36.dp
private const val INITIAL_TEXT_SCALE = 0.4f
private const val CONTRAST_OFFSET = 0.05f
private val RingWidth = 2.dp
private val DarkOnLight = Color(0xFF14201B)
private val SampleNames = listOf("Nam", "Lan", "Tôi", "Huy", "Minh", "Đức")

/** First letter of [name] in upper case ("?" when the name is blank); works for Vietnamese letters with accents. */
fun initialOf(name: String): String {
    val first = name.trim().firstOrNull() ?: return "?"
    return first.uppercaseChar().toString()
}

/** Colour for [name]: the same name always gets the same colour from [CategoryPalette]. */
fun avatarColor(name: String): Color = CategoryPalette[Math.floorMod(name.trim().hashCode(), CategoryPalette.size)]

/** Whichever of white or dark text has the higher contrast on [background]. */
fun avatarContentColor(background: Color): Color =
    if (contrastRatio(background, Color.White) >= contrastRatio(background, DarkOnLight)) Color.White else DarkOnLight

/** WCAG contrast ratio of two opaque colours, from 1 to 21. */
fun contrastRatio(a: Color, b: Color): Float {
    val lighter = maxOf(a.luminance(), b.luminance())
    val darker = minOf(a.luminance(), b.luminance())
    return (lighter + CONTRAST_OFFSET) / (darker + CONTRAST_OFFSET)
}

/**
 * Round badge with the first letter of [name] on a colour picked from the name. Decorative: the name is always
 * shown beside it, so screen readers skip it. [borderColor] draws a ring, used where avatars overlap.
 */
@Composable
fun InitialAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = DefaultInitialSize,
    borderColor: Color = Color.Unspecified
) {
    val color = avatarColor(name)
    val ring = if (borderColor == Color.Unspecified) {
        Modifier
    } else {
        Modifier.border(BorderStroke(RingWidth, borderColor), CircleShape)
    }
    Box(
        modifier = modifier
            .size(size)
            .then(ring)
            .clip(CircleShape)
            .background(color)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initialOf(name),
            color = avatarContentColor(color),
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * INITIAL_TEXT_SCALE).sp
        )
    }
}

@Composable
private fun InitialAvatarSamples() {
    Surface {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SampleNames.forEach { InitialAvatar(it) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun InitialAvatarLightPreview() = FundMateTheme(darkTheme = false) { InitialAvatarSamples() }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun InitialAvatarDarkPreview() = FundMateTheme(darkTheme = true) { InitialAvatarSamples() }
