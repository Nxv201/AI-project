package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme

/** Space under the last row of the ledger's lists, so the two buttons never cover it. */
internal val LedgerFabsClearance = 148.dp

private val AddSize = 60.dp
private val AddCorner = 20.dp
private val ScanSize = 48.dp
private val ScanCorner = 16.dp
private val ScanIconSize = 24.dp

/** "+" at the bottom right, under the smaller button that scans a QR code. */
@Composable
internal fun LedgerFabs(onScanClick: () -> Unit, onAddClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FloatingActionButton(
            onClick = onScanClick,
            shape = RoundedCornerShape(ScanCorner),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(ScanSize)
        ) {
            Icon(Icons.Rounded.QrCodeScanner, stringResource(R.string.scan_title), Modifier.size(ScanIconSize))
        }
        FloatingActionButton(
            onClick = onAddClick,
            shape = RoundedCornerShape(AddCorner),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(AddSize)
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.ledger_add))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LedgerFabsLightPreview() = FundMateTheme(darkTheme = false) { LedgerFabs({}, {}) }

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun LedgerFabsDarkPreview() = FundMateTheme(darkTheme = true) { LedgerFabs({}, {}) }
