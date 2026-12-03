package com.example.platform

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.ShambaHubDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** MIGRATION_6_7 must produce exactly the tables/columns/indices Room expects, or upgraded installs would crash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationSchemaTest {
    private val tables = listOf("attendance_records", "loans", "farm_assets", "equipment", "equipment_maintenance", "breeding_records", "notification_preferences")

    private fun describe(db: SupportSQLiteDatabase, table: String): List<String> {
        val cols = mutableListOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { c -> while (c.moveToNext()) cols += "${c.getString(1)}:${c.getString(2)}:notnull=${c.getInt(3)}:pk=${c.getInt(5)}" }
        db.query("PRAGMA index_list(`$table`)").use { c -> while (c.moveToNext()) cols += "index:${c.getString(1)}" }
        return cols.sorted()
    }

    @Test
    fun migratedSchemaMatchesRoomSchema() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val room = Room.inMemoryDatabaseBuilder(ctx, ShambaHubDatabase::class.java).allowMainThreadQueries().build()
        val expected = tables.associateWith { describe(room.openHelper.writableDatabase, it) }
        room.close()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx).name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                }).build()
        )
        val db = helper.writableDatabase
        ShambaHubDatabase.MIGRATION_6_7.migrate(db)
        tables.forEach { t ->
            assertTrue("$t created by migration", describe(db, t).isNotEmpty())
            assertEquals("schema of $t", expected.getValue(t), describe(db, t))
        }
        db.close()
    }
}
