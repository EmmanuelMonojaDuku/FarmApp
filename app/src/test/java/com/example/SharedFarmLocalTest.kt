package com.example

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cloud.SharedFarmInfo
import com.example.cloud.SharedFarmLocal
import com.example.cloud.SharedMember
import com.example.data.database.ShambaHubDatabase
import com.example.data.model.EnterpriseCategory
import com.example.data.model.FarmEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserRole
import com.example.security.FarmRole
import com.example.security.effectiveUserOnFarm
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.isAllowedFor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SharedFarmLocalTest {
    private lateinit var db: ShambaHubDatabase

    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), ShambaHubDatabase::class.java)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ShambaHubDatabase::class.java).allowMainThreadQueries().build()
    }
    @After fun close() = db.close()

    private val info = SharedFarmInfo("farm_shared", "Hill Farm", "ownerUid", "UGX")
    private fun me(role: FarmRole) = SharedMember("me", "me@x.ug", "Me", role.label, com.example.cloud.SharedFarmDocs.switchesFor(role))
    private suspend fun user(role: UserRole = UserRole.FARMER) = UserEntity(id = "me", fullName = "Me", email = "me@x.ug", passwordHash = "x", phoneNumber = "", role = role).also { db.userDao().insertUser(it) }

    @Test fun `joining creates the local farm, the member switches and the link`() = runBlocking {
        user()
        SharedFarmLocal(db.syncDao()).join(info, me(FarmRole.ACCOUNTANT), "me")
        val farm = db.syncDao().getFarmById("farm_shared")!!
        assertEquals("shared:ownerUid", farm.ownerUserId)
        val m = db.syncDao().getFarmMember("farm_shared", "me")!!
        assertTrue(m.canViewFinance); assertFalse(m.canManagePoultry)
        assertEquals("Accountant", m.roleLabel)
        val link = db.syncDao().getSharedLink("farm_shared")!!
        assertFalse(link.isOwner); assertEquals("me", link.localUserId)
    }

    @Test fun `a role change updates the member switches`() = runBlocking {
        user()
        val local = SharedFarmLocal(db.syncDao())
        local.join(info, me(FarmRole.ACCOUNTANT), "me")
        local.applyMembership("farm_shared", "me", me(FarmRole.VIEWER))
        val m = db.syncDao().getFarmMember("farm_shared", "me")!!
        assertFalse(m.canViewFinance); assertEquals("Viewer", m.roleLabel)
    }

    @Test fun `leaving removes the farm, its records, its queue and the link`() = runBlocking {
        user()
        val local = SharedFarmLocal(db.syncDao())
        local.join(info, me(FarmRole.WORKER), "me")
        db.syncDao().upsertEnterprise(com.example.data.model.EnterpriseEntity(id = "ent1", farmId = "farm_shared", name = "Layers", category = EnterpriseCategory.POULTRY))
        local.forget("farm_shared")
        assertNull(db.syncDao().getFarmById("farm_shared"))
        assertNull(db.syncDao().getEnterpriseById("ent1"))
        assertNull(db.syncDao().getFarmMember("farm_shared", "me"))
        assertNull(db.syncDao().getSharedLink("farm_shared"))
    }

    @Test fun `a shared farm's members are treated as workers, owners and admins are not`() = runBlocking {
        val u = user()
        val ownFarm = FarmEntity(id = "own", ownerUserId = "me", name = "Mine", location = "", district = "-")
        val shared = FarmEntity(id = "s", ownerUserId = "shared:ownerUid", name = "Theirs", location = "", district = "-")
        assertEquals(UserRole.FARMER, effectiveUserOnFarm(u, ownFarm)!!.role)
        assertEquals(UserRole.FARM_WORKER, effectiveUserOnFarm(u, shared)!!.role)
        assertEquals(UserRole.ADMIN, effectiveUserOnFarm(u.copy(role = UserRole.ADMIN), shared)!!.role)
        assertNull(effectiveUserOnFarm(null, shared))
    }

    @Test fun `an accountant on a shared farm sees finance but not operations`() = runBlocking {
        user()
        SharedFarmLocal(db.syncDao()).join(info, me(FarmRole.ACCOUNTANT), "me")
        val m = db.syncDao().getFarmMember("farm_shared", "me")!!
        assertTrue(MainTab.FINANCE.isAllowedFor(UserRole.FARM_WORKER, m))
        assertFalse(MainTab.OPERATIONS.isAllowedFor(UserRole.FARM_WORKER, m))
        assertFalse(MainTab.LIVESTOCK.isAllowedFor(UserRole.FARM_WORKER, m))
    }

    @Test fun `migration 7 to 8 adds the shared farm links table and keeps existing data`() {
        helper.createDatabase("migration-test", 7).apply {
            execSQL("INSERT INTO farms (id, ownerUserId, name, location, district, farmType, primaryPoultryType, approximateBirds, productionGoal, currency, farmSize, sizeUnit, ownershipType, managerName, isArchived, createdAt, updatedAt) VALUES ('f1','u1','Hill','','-','MIXED','LAYERS',0,'','UGX',0.0,'Acres','','',0,1,1)")
            close()
        }
        val migrated = helper.runMigrationsAndValidate("migration-test", 8, true, *ShambaHubDatabase.ALL_MIGRATIONS)
        migrated.query("SELECT name FROM farms WHERE id='f1'").use { assertTrue(it.moveToFirst()); assertEquals("Hill", it.getString(0)) }
        migrated.query("SELECT COUNT(*) FROM shared_farm_links").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
    }
}
