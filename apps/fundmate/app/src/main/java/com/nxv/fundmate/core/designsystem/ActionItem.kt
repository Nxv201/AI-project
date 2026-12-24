package com.nxv.fundmate.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** One thing to do in a bottom sheet, which it closes first. Not shown when [onClick] is null. */
@Composable
fun ActionItem(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    onDismiss: () -> Unit,
    color: Color = MaterialTheme.colorScheme.onSurface,
    detail: String? = null
) {
    if (onClick == null) return
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = if (detail != null) ({ Text(detail) }) else null,
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = color,
            leadingIconColor = color
        ),
        modifier = Modifier.clickable {
            onDismiss()
            onClick()
        }
    )
}
