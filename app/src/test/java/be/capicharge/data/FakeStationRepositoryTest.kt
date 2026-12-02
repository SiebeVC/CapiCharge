package be.capicharge.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FakeStationRepositoryTest {

    @Test
    fun nearbyStations_areSortedByDistance() {
        val distances = FakeStationRepository.nearbyStations().map { it.distanceKm }
        assertEquals(distances.sorted(), distances)
    }

    @Test
    fun station_returnsNullForUnknownId() {
        assertNull(FakeStationRepository.station("does-not-exist"))
    }
}
