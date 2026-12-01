package app.kompas.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Opens the exported v1 schema. A later version adds its migration here and calls
 * [MigrationTestHelper.runMigrationsAndValidate].
 */
@RunWith(AndroidJUnit4::class)
class SchemaV1Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun version1SchemaLoadsAndMatchesTheExport() {
        val created = helper.createDatabase(NAME, 1)
        val tables = created.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'medication'",
        )
        assertTrue(tables.moveToFirst())
        tables.close()
        created.close()

        val validated = helper.runMigrationsAndValidate(NAME, 1, true)
        validated.close()
    }

    private companion object {
        const val NAME = "kompas-schema-v1"
    }
}
