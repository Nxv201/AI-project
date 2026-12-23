package com.nxv.fundmate.core.payment

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class BankAppTest {
    /** Android says an app isn't installed when its package is missing there. */
    @Test fun ac77_theManifestListsEveryBankApp() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val listed = Regex("""<package android:name="([^"]+)" />""").findAll(manifest).map { it.groupValues[1] }
        assertEquals(BankApp.entries.map { it.packageName }.sorted(), listed.toList().sorted())
    }
}
