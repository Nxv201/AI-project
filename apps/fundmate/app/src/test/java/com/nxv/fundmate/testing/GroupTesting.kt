package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.model.NewContribution

/** One contribution on its own, for tests that are not about saving several people at once. */
suspend fun GroupRepository.addContribution(input: NewContribution): String = addContributions(listOf(input)).single()

suspend fun GroupRepository.deleteContribution(id: String) = deleteContributions(listOf(id))
