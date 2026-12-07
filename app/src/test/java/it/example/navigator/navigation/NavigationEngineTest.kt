package it.example.navigator.navigation

import it.example.navigator.data.routing.Maneuver
import it.example.navigator.data.routing.Route
import it.example.navigator.data.routing.RoutePoint
import it.example.navigator.data.routing.TravelMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationEngineTest {

    // Percorso sintetico di prova: 1,1 km a nord, poi 0,8 km a est.
    private val p0 = RoutePoint(45.0000, 9.0000)
    private val p1 = RoutePoint(45.0100, 9.0000)
    private val p2 = RoutePoint(45.0100, 9.0100)
    private val l1 = GeoMath.distance(p0, p1)
    private val l2 = GeoMath.distance(p1, p2)
    private val route = Route(
        distanceMeters = l1 + l2,
        durationSeconds = 300.0,
        shape = listOf(p0, p1, p2),
        maneuvers = listOf(
            Maneuver("Dirigiti a nord.", l1, 120.0, 0),
            Maneuver("Svolta a destra.", l2, 90.0, 1),
            Maneuver("Sei arrivato.", 0.0, 0.0, 2),
        ),
    )

    private fun engine(mode: TravelMode = TravelMode.CAR) = NavigationEngine(route, mode)

    @Test
    fun startShowsFirstTurnAndRemainingDistance() {
        val u = engine().onLocation(45.0, 9.0, 5f)
        assertEquals("Svolta a destra.", u.upcomingInstruction)
        assertEquals(l1, u.distanceToUpcomingMeters!!, 3.0)
        assertEquals(l1 + l2, u.remainingMeters, 3.0)
        assertEquals(300.0, u.remainingSeconds, 1.0)
        assertEquals(listOf("Dirigiti a nord."), u.announcements)
        assertFalse(u.arrived)
        assertFalse(u.offRoute)
    }

    @Test
    fun midwayOnFirstLegHalvesTheDistanceToTheTurn() {
        val e = engine()
        e.onLocation(45.0, 9.0, 5f)
        val u = e.onLocation(45.005, 9.0, 5f)
        assertEquals(l1 / 2, u.distanceToUpcomingMeters!!, 3.0)
        assertEquals(l1 / 2 + l2, u.remainingMeters, 3.0)
    }

    @Test
    fun farAnnouncementIsSpokenOnlyOnce() {
        val e = engine()
        e.onLocation(45.0, 9.0, 5f)
        val first = e.onLocation(45.0078, 9.0, 5f)
        assertEquals(listOf("Tra 250 metri, svolta a destra."), first.announcements)
        val second = e.onLocation(45.0079, 9.0, 5f)
        assertTrue(second.announcements.isEmpty())
    }

    @Test
    fun nearAnnouncementUsesPlainInstruction() {
        val e = engine()
        e.onLocation(45.0, 9.0, 5f)
        val u = e.onLocation(45.0096, 9.0, 5f)
        assertEquals(listOf("Svolta a destra."), u.announcements)
    }

    @Test
    fun afterTheTurnTheUpcomingManeuverIsTheArrival() {
        val e = engine()
        e.onLocation(45.0, 9.0, 5f)
        val u = e.onLocation(45.01, 9.005, 5f)
        assertEquals("Sei arrivato.", u.upcomingInstruction)
        assertEquals(l2 / 2, u.distanceToUpcomingMeters!!, 3.0)
    }

    @Test
    fun offRouteNeedsThreeConsecutiveFixes() {
        val e = engine()
        // circa 100 m a est del percorso
        assertFalse(e.onLocation(45.005, 9.0013, 5f).offRoute)
        assertFalse(e.onLocation(45.005, 9.0013, 5f).offRoute)
        assertTrue(e.onLocation(45.005, 9.0013, 5f).offRoute)
    }

    @Test
    fun comingBackOnRouteResetsTheOffRouteCount() {
        val e = engine()
        e.onLocation(45.005, 9.0013, 5f)
        e.onLocation(45.005, 9.0013, 5f)
        e.onLocation(45.005, 9.0, 5f)
        assertFalse(e.onLocation(45.005, 9.0013, 5f).offRoute)
    }

    @Test
    fun reachingTheEndMarksArrival() {
        val u = engine().onLocation(45.01, 9.01, 5f)
        assertTrue(u.arrived)
        assertTrue(u.announcements.contains("Sei arrivato a destinazione."))
    }

    @Test
    fun recalculatedEngineDoesNotRepeatTheStartInstruction() {
        val u = NavigationEngine(route, TravelMode.CAR, announceStart = false).onLocation(45.0, 9.0, 5f)
        assertTrue(u.announcements.isEmpty())
    }

    @Test
    fun geometryProjectsOntoTheFirstSegment() {
        val g = RouteGeometry(listOf(p0, p1, p2))
        val p = g.project(45.005, 9.0)
        assertEquals(0, p.segmentIndex)
        assertEquals(l1 / 2, p.alongMeters, 3.0)
        assertTrue(p.crossTrackMeters < 1.0)
    }
}
