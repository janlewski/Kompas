package app.kompas.ui.tour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TourControllerTest {
    @Test fun navigationUsesOnlyAvailableTargets() {
        val tour = TourController()
        tour.targets = listOf(TourTarget.Notes, TourTarget.Save, TourTarget.Nav)
        tour.start()
        assertEquals(TourTarget.Notes, tour.current)
        tour.next()
        assertEquals(TourTarget.Save, tour.current)
        tour.back()
        assertEquals(TourTarget.Notes, tour.current)
        tour.back()
        assertEquals(TourTarget.Notes, tour.current)
        tour.next()
        tour.next()
        tour.next()
        assertNull(tour.step)
        tour.start()
        tour.skip()
        assertNull(tour.step)
    }
}
