package com.example

import com.example.cloud.SharedFarmDocs
import com.example.security.FarmRole
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Keeps the documents the app writes in step with `firestore.rules` (the rules tests cover behaviour). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SharedFarmContractTest {
    private val rules = File("../firestore.rules").readText()

    private fun quoted(vararg lists: List<String>) = lists.flatMap { it }.forEach {
        assertTrue("rules do not mention '$it'", rules.contains("'$it'"))
    }

    @Test fun `every field the app writes is known to the rules`() =
        quoted(SharedFarmDocs.MEMBER_KEYS, SharedFarmDocs.INVITE_KEYS, SharedFarmDocs.FARM_KEYS, SharedFarmDocs.AUDIT_KEYS)

    @Test fun `app and rules agree on the permission switches and role names`() {
        val ruleSwitches = Regex("function sfFlagKeys\\(\\) \\{\\s*return \\[(.*?)]").find(rules)!!.groupValues[1]
            .split(",").map { it.trim().trim('\'') }
        assertEquals(SharedFarmDocs.SWITCHES, ruleSwitches)
        val ruleRoles = Regex("function sfAssignableRole\\(r\\) \\{\\s*return r in \\[(.*?)]").find(rules)!!.groupValues[1]
            .split(",").map { it.trim().trim('\'') }
        assertEquals(FarmRole.assignable.map { it.label }.toSet(), ruleRoles.toSet())
    }

    @Test fun `switches granted by a role match the member preset`() {
        FarmRole.assignable.forEach { r ->
            val s = SharedFarmDocs.switchesFor(r)
            assertEquals(SharedFarmDocs.SWITCHES.toSet(), s.keys)
        }
        assertTrue(SharedFarmDocs.switchesFor(FarmRole.ACCOUNTANT)["canViewFinance"]!!)
        assertFalse(SharedFarmDocs.switchesFor(FarmRole.VIEWER).values.any { it })
    }

    @Test fun `emails are normalized and validated like the rules`() {
        assertEquals("kato@x.ug", SharedFarmDocs.normalizeEmail("  Kato@X.ug "))
        assertTrue(SharedFarmDocs.isValidEmail("kato@x.ug"))
        listOf("", "kato", "kato@x", "a b@x.ug", "a/b@x.ug").forEach { assertFalse(it, SharedFarmDocs.isValidEmail(it)) }
    }
}
