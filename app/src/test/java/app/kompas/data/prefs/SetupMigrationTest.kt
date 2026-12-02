package app.kompas.data.prefs

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupMigrationTest {
    private val legacy = booleanPreferencesKey("onboarding_completed")
    private val completed = booleanPreferencesKey("setupCompleted")
    private val tour = booleanPreferencesKey("tourOffered")

    @Test fun legacyCompleteDoesNotReplaySetupOrTour() {
        val prefs = mutablePreferencesOf(legacy to true)
        migrateLegacySetup(prefs)
        assertEquals(true, prefs[completed])
        assertEquals(true, prefs[tour])
        assertNull(prefs[legacy])
    }

    @Test fun newAndIncompleteUsersStillSeeSetup() {
        listOf(mutablePreferencesOf(), mutablePreferencesOf(legacy to false)).forEach { prefs ->
            migrateLegacySetup(prefs)
            assertEquals(false, prefs[completed])
            assertNull(prefs[tour])
            assertNull(prefs[legacy])
        }
    }

    @Test fun migrationDoesNotOverwriteExistingSetupState() {
        val prefs = mutablePreferencesOf(legacy to true, completed to false, tour to false)
        migrateLegacySetup(prefs)
        assertEquals(false, prefs[completed])
        assertEquals(false, prefs[tour])
        assertNull(prefs[legacy])
    }
}
