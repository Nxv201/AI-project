package com.nxv.fundmate.feature.ledger

import app.cash.turbine.test
import com.nxv.fundmate.testing.FakeUiPreferences
import com.nxv.fundmate.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LedgerViewModeViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test fun listByDefault() = runTest {
        LedgerViewModeViewModel(FakeUiPreferences()).viewMode.test {
            assertEquals(LedgerViewMode.LIST, awaitItem())
        }
    }

    @Test fun ac52_choiceIsStored() = runTest {
        val preferences = FakeUiPreferences()
        val viewModel = LedgerViewModeViewModel(preferences)
        viewModel.viewMode.test {
            assertEquals(LedgerViewMode.LIST, awaitItem())
            viewModel.onChange(LedgerViewMode.CALENDAR)
            assertEquals(LedgerViewMode.CALENDAR, awaitItem())
            assertEquals(true, preferences.ledgerCalendar.value)
        }
    }

    @Test fun ac52_storedCalendarIsRestored() = runTest {
        LedgerViewModeViewModel(FakeUiPreferences(calendar = true)).viewMode.test {
            // The default (list) may come first; the stored choice follows.
            val first = awaitItem()
            assertEquals(LedgerViewMode.CALENDAR, if (first == LedgerViewMode.CALENDAR) first else awaitItem())
        }
    }
}
