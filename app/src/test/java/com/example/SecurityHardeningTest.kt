package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.database.ShambaHubDatabase
import com.example.data.model.FarmMemberEntity
import com.example.data.model.UserRole
import com.example.security.FarmRole
import com.example.security.PasswordHasher
import com.example.security.PasswordHasher.Verification
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.isAllowedFor
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityHardeningTest {

    // ---- password hashing -------------------------------------------------------------------------------------

    @Test fun `hashes are salted so equal passwords differ`() {
        val a = PasswordHasher.hash("correct horse"); val b = PasswordHasher.hash("correct horse")
        assertNotEquals(a, b)
        assertTrue(a.startsWith("pbkdf2$"))
    }

    @Test fun `correct password verifies and wrong one does not`() {
        val h = PasswordHasher.hash("s3cret-pass")
        assertEquals(Verification.MATCH, PasswordHasher.verify("s3cret-pass", h))
        assertEquals(Verification.NO_MATCH, PasswordHasher.verify("s3cret-pasS", h))
        assertEquals(Verification.NO_MATCH, PasswordHasher.verify("", h))
    }

    @Test fun `malformed stored hashes never match`() {
        listOf("", "pbkdf2\$", "pbkdf2\$abc\$x\$y", "pbkdf2\$0\$AAAA\$AAAA", "pbkdf2\$1\$%%%\$%%%", "garbage").forEach {
            assertEquals(it, Verification.NO_MATCH, PasswordHasher.verify("x", it))
        }
    }

    @Test fun `legacy sha256 hashes still verify and are flagged for upgrade`() {
        val legacy = MessageDigest.getInstance("SHA-256").digest("shambahub_ea_v1:demo1234".toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals(Verification.MATCH_UPGRADE, PasswordHasher.verify("demo1234", legacy))
        assertEquals(Verification.NO_MATCH, PasswordHasher.verify("other", legacy))
    }

    @Test fun `hashes with fewer iterations are flagged for upgrade`() {
        val weak = PasswordHasher.hash("pw", iterations = 1_000)
        assertEquals(Verification.MATCH_UPGRADE, PasswordHasher.verify("pw", weak))
    }

    @Test fun `unusable passwords are random and cannot be guessed from the uid`() {
        assertNotEquals(PasswordHasher.unusablePassword(), PasswordHasher.unusablePassword())
        assertEquals(Verification.NO_MATCH, PasswordHasher.verify("google_oauth_abc123", PasswordHasher.unusablePassword()))
    }

    // ---- migrations -------------------------------------------------------------------------------------------

    @Test fun `every schema version has a migration so an upgrade can never wipe data`() {
        val version = 7 // keep equal to @Database(version); the test below fails first if it is forgotten
        val migs = ShambaHubDatabase.ALL_MIGRATIONS.toList()
        assertEquals("migrations must run 2->3 ... ->$version", (3..version).toList(), migs.map { it.endVersion })
        migs.forEach { assertEquals(it.startVersion + 1, it.endVersion) }
    }

    @Test fun `schema version constant matches the exported schema file`() {
        val dir = java.io.File("schemas/com.example.data.database.ShambaHubDatabase")
        val newest = dir.listFiles()?.mapNotNull { it.nameWithoutExtension.toIntOrNull() }?.maxOrNull()
        assertEquals("export a schema file for the current version and bump the migration test", 7, newest)
    }

    // ---- roles ------------------------------------------------------------------------------------------------

    private fun member(role: FarmRole) = role.applyTo(FarmMemberEntity(farmId = "f", userId = "u", memberName = "n", memberEmail = "e@x.ug"))
    private fun visible(role: FarmRole) = MainTab.primary.filter { it.isAllowedFor(UserRole.FARM_WORKER, member(role)) }.toSet()

    @Test fun `accountant sees finance and reports but not operations or livestock`() {
        val v = visible(FarmRole.ACCOUNTANT)
        assertTrue(MainTab.FINANCE in v && MainTab.REPORTS in v)
        assertFalse(MainTab.OPERATIONS in v || MainTab.LIVESTOCK in v || MainTab.CROPS in v)
    }

    @Test fun `viewer cannot reach finance livestock operations or settings management`() {
        val v = visible(FarmRole.VIEWER)
        assertFalse(MainTab.FINANCE in v || MainTab.LIVESTOCK in v || MainTab.OPERATIONS in v || MainTab.REPORTS in v)
        assertFalse(member(FarmRole.VIEWER).canManageSettings)
    }

    @Test fun `no assignable role can see people marketplace or platform admin`() {
        FarmRole.assignable.forEach {
            val v = visible(it)
            assertFalse("$it", MainTab.PEOPLE in v || MainTab.MARKETPLACE in v || MainTab.ADMIN in v)
        }
    }

    @Test fun `only the manager sees finance among operational roles and nobody but owners manage settings`() {
        assertTrue(MainTab.FINANCE in visible(FarmRole.MANAGER))
        listOf(FarmRole.SUPERVISOR, FarmRole.WORKER, FarmRole.VETERINARIAN, FarmRole.AGRONOMIST).forEach {
            assertFalse("$it", MainTab.FINANCE in visible(it))
        }
        assertTrue(FarmRole.assignable.none { member(it).canManageSettings })
    }

    @Test fun `role labels round trip`() {
        FarmRole.assignable.forEach { assertEquals(it, FarmRole.fromLabel(it.label)) }
        assertEquals(null, FarmRole.fromLabel("Chief"))
    }
}
