package com.nxv.fundmate.feature.groups

import android.content.Context
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.LinkedEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeleteEntryDialogTest {
    private val resources: Resources = ApplicationProvider.getApplicationContext<Context>().resources

    /** "m0" is me. */
    private fun paidIn(memberId: String, personal: LinkedEntry? = null) = GroupHistoryItem.ContributionItem(
        Contribution("c-$memberId", "g", memberId, 250_000, LocalDate.of(2026, 12, 17), "", 1, personal)
    )

    private val inMyLedger = paidIn("m0", LinkedEntry(250_000, "cash"))

    private fun question(item: GroupHistoryItem, vararg others: GroupHistoryItem) =
        deleteMessage(resources, item, listOf(item) + others)

    @Test fun ac111_onlyWhatIsInMyLedger_isSaidToLeaveIt() {
        assertEquals("Khoản chi \"Quỹ nhóm\" trong sổ cá nhân cũng sẽ bị xoá.", question(inMyLedger))
        assertEquals("Số dư sẽ được tính lại. Không hoàn tác được.", question(paidIn("m0")))
        assertEquals("Số dư sẽ được tính lại. Không hoàn tác được.", question(paidIn("m1")))
        val payout = inMyLedger.copy(inMyLedger.contribution.copy(amount = -250_000))
        assertEquals("Khoản thu trong sổ cá nhân cũng sẽ bị xoá.", question(payout))
    }

    @Test fun ac102_savedTogether_countsTheOthers_andWarnsAboutMyLedger() {
        val together = "Khoản này được ghi cùng lần với 1 khoản khác."
        assertEquals(together, question(paidIn("m1"), paidIn("m2")))
        assertEquals(
            "$together Xoá cả lần thì khoản chi \"Quỹ nhóm\" trong sổ cá nhân cũng bị xoá.",
            question(paidIn("m1"), inMyLedger)
        )
        assertEquals(together, question(paidIn("m1"), paidIn("m0")))
        assertEquals(
            "$together Khoản chi \"Quỹ nhóm\" trong sổ cá nhân cũng sẽ bị xoá.",
            question(inMyLedger, paidIn("m1"))
        )
    }
}
