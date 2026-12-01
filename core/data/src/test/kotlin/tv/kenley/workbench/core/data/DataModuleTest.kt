package tv.kenley.workbench.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataModuleTest {
  @Test
  fun opensWorkbenchDb() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val database = DataModule.database(context)
    try {
      DataModule.heliosDao(database)
      assertEquals(DATABASE_NAME, database.openHelper.databaseName)
      assertTrue(database.openHelper.writableDatabase.isOpen)
    } finally {
      database.close()
    }
  }
}
