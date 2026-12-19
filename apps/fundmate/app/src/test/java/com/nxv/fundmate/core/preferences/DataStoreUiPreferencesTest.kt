package com.nxv.fundmate.core.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreUiPreferencesTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.preferences(file: File) = DataStoreUiPreferences(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
    )

    @Test fun balanceIsShownByDefault() = runTest(UnconfinedTestDispatcher()) {
        val preferences = preferences(File(folder.root, "ui.preferences_pb"))
        assertFalse(preferences.balanceHidden.first())
    }

    @Test fun hiddenChoiceIsWrittenAndReadBack() = runTest(UnconfinedTestDispatcher()) {
        val preferences = preferences(File(folder.root, "ui.preferences_pb"))
        preferences.setBalanceHidden(true)
        assertTrue(preferences.balanceHidden.first())
        preferences.setBalanceHidden(false)
        assertFalse(preferences.balanceHidden.first())
    }
}
