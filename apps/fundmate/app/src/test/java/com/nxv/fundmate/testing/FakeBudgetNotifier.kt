package com.nxv.fundmate.testing

import com.nxv.fundmate.core.domain.BudgetAlert
import com.nxv.fundmate.core.domain.BudgetNotifier

class FakeBudgetNotifier(override var canNotify: Boolean = true) : BudgetNotifier {
    val sent = mutableListOf<BudgetAlert>()

    override fun notify(alerts: List<BudgetAlert>) {
        sent += alerts
    }
}
