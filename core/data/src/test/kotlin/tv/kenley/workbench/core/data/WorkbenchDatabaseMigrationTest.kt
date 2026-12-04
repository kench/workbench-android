package tv.kenley.workbench.core.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkbenchDatabaseMigrationTest {
  @get:Rule
  val helper =
    MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), WorkbenchDatabase::class.java)

  @Test
  fun version1To2_keepsTheDevicesAndAddsReports() {
    helper.createDatabase(NAME, 1).use { db ->
      db.execSQL(
        "INSERT INTO helios_device (id, thing_name, role, enabled) VALUES ('d-1', 't-1', 'Scanner', 1)",
      )
    }

    helper.runMigrationsAndValidate(NAME, 2, true).use { db ->
      db.query("SELECT thing_name FROM helios_device").use {
        it.moveToFirst()
        assertEquals("t-1", it.getString(0))
      }
      db.query("SELECT COUNT(*) FROM helios_device_report").use {
        it.moveToFirst()
        assertEquals(0, it.getInt(0))
      }
    }
  }

  @Test
  fun version2To3_keepsTheDevicesWithoutNames() {
    helper.createDatabase(NAME, 2).use { db ->
      db.execSQL(
        "INSERT INTO helios_device (id, thing_name, role, enabled) VALUES ('d-1', 't-1', 'Scanner', 1)",
      )
    }

    helper.runMigrationsAndValidate(NAME, 3, true).use { db ->
      db.query("SELECT thing_name, name FROM helios_device").use {
        it.moveToFirst()
        assertEquals("t-1", it.getString(0))
        assertTrue(it.isNull(1))
      }
    }
  }

  private companion object {
    const val NAME = "migration-test.db"
  }
}
