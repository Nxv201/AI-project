package com.nxv.fundmate.core.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreBudgetSettingsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.settings() = DataStoreBudgetSettings(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "ui.preferences_pb") }
    )

    @Test fun calendarMonthByDefault() = runTest(UnconfinedTestDispatcher()) {
        assertEquals(1, settings().startDay.first())
    }

    @Test fun startDayIsWrittenAndReadBack() = runTest(UnconfinedTestDispatcher()) {
        val settings = settings()
        settings.setStartDay(5)
        assertEquals(5, settings.startDay.first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun dayAfterThe28thIsRefused() = runTest(UnconfinedTestDispatcher()) {
        settings().setStartDay(29)
    }

    @Test fun alertsAreOnByDefault_andCanBeTurnedOff() = runTest(UnconfinedTestDispatcher()) {
        val settings = settings()
        assertTrue(settings.alertsEnabled.first())
        settings.setAlertsEnabled(false)
        assertFalse(settings.alertsEnabled.first())
    }
}
