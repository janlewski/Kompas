package app.kompas.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepPresetsTest {
    @Test fun acceptsDistinctMinutesIncludingBounds() {
        assertEquals(listOf(0, 360, 1440), parsePresets("0, 360, 1440"))
    }

    @Test fun rejectsIncompleteDuplicateAndOutOfRangeValues() {
        listOf("", "360,", "360,360", "-1", "1441", "1,2,3,4,5", "seven").forEach {
            assertNull(it, parsePresets(it))
        }
    }
}
