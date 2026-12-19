package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val ButtonSize = 40.dp

/** A 40dp white circle holding an icon, as on the mockup's top bars (prev/next month, back, close, share). */
@Composable
fun RoundIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.padding(horizontal = 4.dp).size(ButtonSize),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surface,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
        ),
        content = content
    )
}

private const val DISABLED_ALPHA = 0.38f

@Composable
private fun RoundIconButtonSamples() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(Modifier.padding(16.dp)) {
            RoundIconButton(onClick = {}) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) }
            RoundIconButton(onClick = {}, enabled = false) { Icon(Icons.Filled.Close, null) }
        }
    }
}

@Preview
@Composable
private fun RoundIconButtonLightPreview() = FundMateTheme(darkTheme = false) { RoundIconButtonSamples() }

@Preview
@Composable
private fun RoundIconButtonDarkPreview() = FundMateTheme(darkTheme = true) { RoundIconButtonSamples() }

/** Top bars sit on the screen background, so white round buttons and cards stand out as in the mockup. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun fundMateTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background,
    scrolledContainerColor = MaterialTheme.colorScheme.background
)

/** Title of a top-level tab (Nhóm, Nợ, Tiết kiệm), large and bold like "Tháng 12/2026" on the ledger. */
@Composable
fun TopLevelTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
}
