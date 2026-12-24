package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.model.NewContribution
import java.time.LocalDate
import kotlinx.coroutines.flow.update

/** One contribution on its own, for tests that are not about saving several people at once. */
suspend fun GroupRepository.addContribution(input: NewContribution): String = addContributions(listOf(input)).single()

suspend fun GroupRepository.deleteContribution(id: String) = deleteContributions(listOf(id))

/** Makes a member somebody who left. */
fun FakeGroupRepository.leave(memberId: String, on: LocalDate = LocalDate.of(2026, 12, 10)) =
    members.update { list -> list.map { if (it.id == memberId) it.copy(leftOn = on) else it } }
