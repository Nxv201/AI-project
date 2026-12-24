package com.nxv.fundmate.feature.groups

import android.content.Context
import android.content.res.Resources
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.model.LinkedEntry
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeGroupAdminRepository
import com.nxv.fundmate.testing.FakeGroupRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.FakeWalletRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.deleteContribution
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PayoutViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val resources: Resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val repository = FakeGroupRepository()
    private val cash = Wallet(Wallet.DEFAULT_ID, Wallet.DEFAULT_NAME, WalletType.CASH, 0)
    private val bank = Wallet("mb", "MB", WalletType.BANK, 0)
    private val wallets = FakeWalletRepository().also { it.set(cash, bank) }
    private val today = LocalDate.of(2026, 12, 17)
    private lateinit var me: Member
    private lateinit var an: Member

    @Before fun setUp() = runTest {
        repository.createGroup(
            NewGroup(
                "CLB",
                listOf(NewMember("Tôi", MemberRole.TREASURER, true), NewMember("An", MemberRole.MEMBER, false))
            )
        )
        val (first, second) = repository.members.value
        me = first
        an = second
    }

    private fun viewModel(vararg route: Pair<String, Any>) = viewModel(SavedStateHandle(mapOf(*route)))

    private fun viewModel(handle: SavedStateHandle): PayoutViewModel {
        handle["groupId"] = me.groupId
        return PayoutViewModel(handle, repository, FakeGroupAdminRepository(repository), wallets, FakeTimeProvider())
    }

    private suspend fun move(member: Member, amount: Long, personal: PersonalEntry = PersonalEntry.Default) =
        repository.addContribution(NewContribution(me.groupId, member.id, amount, today, "", personal))

    private suspend fun expense(amount: Long, payer: Member?, forWhom: Member) =
        repository.addExpense(NewGroupExpense(me.groupId, "Sân", amount, payer?.id, listOf(forWhom.id), today, ""))

    private fun entryOf(id: String) = repository.contributions.value.single { it.id == id }.personal

    private fun PayoutViewModel.warning() = payoutWarning(resources, uiState.value)

    private fun PayoutViewModel.ownMoney() = ownMoneyText(resources, uiState.value)

    @Test fun ac140_startsWithTheBalance_andWarnsWithoutBlocking() = runTest {
        move(an, 100_000)
        expense(20_000, payer = null, forWhom = me)
        val vm = viewModel("forMemberId" to an.id)
        assertEquals("100000", vm.uiState.value.amountText)
        assertEquals("Quỹ chỉ còn 80.000đ.", vm.warning())

        vm.onAmountChange("130.000")
        assertEquals("Nhiều hơn số dư. Sau khi trả, An sẽ nợ 30.000đ. Quỹ chỉ còn 80.000đ.", vm.warning())
        assertTrue(vm.uiState.value.canSave)

        vm.onAmountChange("")
        assertNull(vm.warning())
        assertFalse(vm.uiState.value.canSave)
        vm.onSave()
        assertEquals(2, repository.contributions.value.size + repository.expenses.value.size)

        vm.onAmountChange("80000")
        assertNull(vm.warning())
        vm.onSave()
        vm.onSave()
        assertTrue(vm.uiState.value.saved)
        assertEquals(1, repository.contributions.value.count { it.amount < 0 })
        val saved = repository.contributions.value.last()
        assertEquals(an.id to -80_000L, saved.memberId to saved.amount)
        assertNull(saved.personal)
    }

    @Test fun ac134_saysWhichPartIsMyOwnMoney_andBooksTheRest() = runTest {
        move(me, 2_000_000)
        expense(500_000, payer = me, forWhom = me)
        expense(1_300_000, payer = null, forWhom = me)
        val vm = viewModel("forMemberId" to me.id)
        assertEquals("700000", vm.uiState.value.amountText)
        assertEquals(listOf(cash, bank), vm.uiState.value.wallets)

        vm.onPersonalChange(PersonalEntry.InWallet(bank.id))
        assertEquals(
            "Trong 700.000đ này có 500.000đ bạn từng ứng, sổ cá nhân chưa trừ nên không ghi lại. " +
                "Ghi thu 200.000đ vào MB.",
            vm.ownMoney()
        )
        vm.onPersonalChange(PersonalEntry.None)
        assertNull(vm.ownMoney())
        vm.onPersonalChange(PersonalEntry.InWallet(bank.id))
        vm.onAmountChange("500000")
        assertEquals(
            "500.000đ này là tiền bạn từng ứng, sổ cá nhân chưa trừ nên không ghi lại.",
            vm.ownMoney()
        )

        vm.onAmountChange("700000")
        vm.onSave()
        assertEquals(LinkedEntry(200_000, bank.id), repository.contributions.value.last().personal)
    }

    @Test fun ac139_savingAPayoutUnchanged_keepsItsPersonalEntry() = runTest {
        val inBank = PersonalEntry.InWallet(bank.id)
        expense(300_000, payer = me, forWhom = an)
        val allMine = move(me, -300_000, inBank)
        expense(100_000, payer = me, forWhom = an)
        val partMine = move(me, -250_000, inBank)
        val noEntry = move(me, -80_000, PersonalEntry.None)
        expense(300_000, payer = me, forWhom = an)
        val before = repository.contributions.value
        assertEquals(listOf(null, LinkedEntry(150_000, bank.id), null), before.map { it.personal })

        val choices = listOf(allMine, partMine, noEntry).map { id ->
            val vm = viewModel("contributionId" to id)
            val choice = vm.uiState.value.personal
            vm.onSave()
            assertTrue(vm.uiState.value.saved)
            choice
        }

        assertEquals(before, repository.contributions.value)
        assertEquals(listOf(PersonalEntry.InWallet(cash.id), inBank, PersonalEntry.None), choices)
    }

    @Test fun ac139_afterAnAdvanceWasCorrected_pickingTheWalletAgainBooksTheRest() = runTest {
        val advance = expense(300_000, payer = me, forWhom = an)
        val payout = move(me, -300_000)
        repository.updateExpense(
            advance,
            NewGroupExpense(me.groupId, "Sân", 100_000, me.id, listOf(an.id), today, "")
        )
        val vm = viewModel("contributionId" to payout)
        assertEquals(PersonalEntry.None, vm.uiState.value.personal)

        vm.onPersonalChange(PersonalEntry.InWallet(bank.id))
        vm.onSave()

        assertEquals(LinkedEntry(200_000, bank.id), entryOf(payout))
    }

    @Test fun editing_keepsTheDraftOnceItIsFilledIn_andClosesWhenThePayoutIsGone() = runTest {
        val date = today.minusDays(3)
        move(an, 100_000)
        val payout = repository.addContribution(NewContribution(me.groupId, an.id, -60_000, date, "Tháng 12"))
        val handle = SavedStateHandle(mapOf("contributionId" to payout))
        val vm = viewModel(handle)
        with(vm.uiState.value) {
            assertEquals(listOf("60000", date, "Tháng 12", an), listOf(amountText, this.date, note, member))
            assertEquals(100_000L, info.balance)
            assertTrue(wallets.isEmpty())
        }
        vm.onAmountChange("70000")

        assertEquals("70000", viewModel(handle).uiState.value.amountText)

        repository.deleteContribution(payout)
        assertTrue(viewModel(handle).uiState.value.saved)
    }
}
