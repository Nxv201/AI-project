package com.nxv.fundmate.feature.groups

import android.content.Context
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeleteEntryDialogTest {
    private val resources: Resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val members = listOf("Tôi", "An", "Bình").mapIndexed { i, name ->
        Member("m$i", "g", name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, i == 0, i)
    }

    private fun paidIn(memberId: String) = GroupHistoryItem.ContributionItem(
        Contribution("c-$memberId", "g", memberId, 250_000, LocalDate.of(2026, 12, 17), "", 1)
    )

    private fun question(item: GroupHistoryItem, vararg others: GroupHistoryItem) =
        deleteMessage(resources, item, listOf(item) + others, members.associateBy { it.id })

    @Test fun ac102_savedAlone_asksAsBefore() {
        assertEquals("Số dư sẽ được tính lại. Không hoàn tác được.", question(paidIn("m1")))
        assertEquals("Khoản chi \"Quỹ nhóm\" trong sổ cá nhân cũng sẽ bị xoá.", question(paidIn("m0")))
    }

    @Test fun ac102_savedTogether_countsTheOthers_andWarnsAboutMyLedger() {
        val together = "Khoản này được ghi cùng lần với 1 khoản khác."
        assertEquals(together, question(paidIn("m1"), paidIn("m2")))
        assertEquals(
            "$together Xoá cả lần thì khoản chi \"Quỹ nhóm\" trong sổ cá nhân cũng bị xoá.",
            question(paidIn("m1"), paidIn("m0"))
        )
        assertEquals(
            "$together Khoản chi \"Quỹ nhóm\" trong sổ cá nhân cũng sẽ bị xoá.",
            question(paidIn("m0"), paidIn("m1"))
        )
    }
}
