package com.nxv.fundmate.feature.ledger

import app.cash.turbine.test
import com.nxv.fundmate.testing.FakeUiPreferences
import com.nxv.fundmate.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BalanceVisibilityViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test fun balanceIsShownByDefault() = runTest {
        val viewModel = BalanceVisibilityViewModel(FakeUiPreferences())
        viewModel.balanceHidden.test {
            assertEquals(false, awaitItem())
        }
    }

    @Test fun toggleHidesThenShowsAndIsStored() = runTest {
        val preferences = FakeUiPreferences()
        val viewModel = BalanceVisibilityViewModel(preferences)
        viewModel.balanceHidden.test {
            assertEquals(false, awaitItem())
            viewModel.onToggle()
            assertEquals(true, awaitItem())
            assertEquals(true, preferences.balanceHidden.value)
            viewModel.onToggle()
            assertEquals(false, awaitItem())
        }
    }

    @Test fun storedChoiceIsRestored() = runTest {
        val viewModel = BalanceVisibilityViewModel(FakeUiPreferences(hidden = true))
        viewModel.balanceHidden.test {
            // The default (shown) may come first; the stored choice follows.
            val first = awaitItem()
            assertTrue(if (first) first else awaitItem())
        }
    }
}
