package com.nxv.fundmate.feature.groups

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1200dp")
class GroupMembersCardTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun ac125_eachMember_saysWhenTheyLastPaidIn_andOpens() {
        val names = listOf("Tôi", "An", "Bình", "Chi", "Em")
        val members = names.mapIndexed { i, name ->
            Member("m$i", "g", name, if (i == 0) MemberRole.TREASURER else MemberRole.MEMBER, i == 0, i)
        }.map { if (it.name == "Em") it.copy(leftOn = LocalDate.of(2026, 12, 1)) else it }
        val contributions = listOf(
            Triple("Tôi", "2026-12-01", 100_000L),
            Triple("An", "2026-11-02", 100_000L),
            Triple("An", "2026-12-16", 100_000L),
            Triple("An", "2026-12-17", -50_000L),
            Triple("Bình", "2026-12-17", -10_000L),
            Triple("Chi", "2025-12-16", 100_000L),
            Triple("Em", "2026-11-02", 100_000L)
        ).mapIndexed { i, (name, day, amount) ->
            Contribution("c$i", "g", "m${names.indexOf(name)}", amount, LocalDate.parse(day), "", i.toLong())
        }
        val opened = mutableListOf<String>()
        composeRule.setContent {
            FundMateTheme(dynamicColor = false) {
                LazyColumn {
                    item {
                        GroupMembersCard(
                            state = GroupDetailUiState.Success(
                                group = Group("g", "CLB", 0),
                                members = members,
                                balance = GroupBalanceCalculator.calculate(members, contributions, emptyList()),
                                history = GroupHistoryItem.merge(contributions, emptyList()),
                                today = LocalDate.of(2026, 12, 17)
                            ),
                            onMemberClick = { opened += it.name },
                            onAddMember = {}
                        )
                    }
                }
            }
        }

        mapOf(
            "Tôi" to "Thủ quỹ · Đóng gần nhất 01/12",
            "An" to "Đóng gần nhất 16/12",
            "Bình" to "Chưa đóng lần nào",
            "Chi" to "Đóng gần nhất 16/12/2025",
            "Em" to "Đã nghỉ"
        ).forEach { (name, note) ->
            composeRule.onNode(hasText(name) and hasText(note)).assertIsDisplayed().performClick()
        }
        assertEquals(names, opened)
    }
}
