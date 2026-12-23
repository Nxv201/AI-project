package com.nxv.fundmate.feature.ledger

import android.net.Uri
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.qr.QrImageReader
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QrImagePickerTest {
    @get:Rule val composeRule = createComposeRule()

    private val viewModel = QrImageViewModel(QrImageReader(ApplicationProvider.getApplicationContext()))

    @Test fun problemIsToldOnce() {
        val message = composeRule.onNodeWithText("Không mở được ảnh này")
        var onLedger by mutableStateOf(true)
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                if (onLedger) {
                    // Like the ledger's own: it goes away with the screen.
                    val snackbarHostState = remember { SnackbarHostState() }
                    rememberQrImagePicker(snackbarHostState, onCode = {}, viewModel)
                    SnackbarHost(snackbarHostState)
                }
            }
        }

        viewModel.onPicked(Uri.parse("file:///missing.jpg"))
        composeRule.waitUntil { message.isDisplayed() }

        // "+" and back, while the message still shows.
        onLedger = false
        composeRule.waitForIdle()
        onLedger = true
        composeRule.waitForIdle()
        message.assertDoesNotExist()
    }
}
