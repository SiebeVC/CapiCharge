package be.capicharge.data

interface StationRepository {
    fun nearbyStations(): List<ChargingStation>
    fun station(id: String): ChargingStation?
}

/** Hard-coded sample data. Replace with a real API client. */
object FakeStationRepository : StationRepository {
    private val stations = listOf(
        ChargingStation("1", "Gent Sint-Pieters", "Koningin Maria Hendrikaplein, Gent", 51.0357, 3.7106, 1.2, 150, 3, 4),
        ChargingStation("2", "Ghelamco Arena", "Ottergemsesteenweg-Zuid 808, Gent", 51.0162, 3.7341, 3.4, 50, 1, 2),
        ChargingStation("3", "Flanders Expo", "Maaltekouter 1, Gent", 51.0242, 3.6918, 4.1, 22, 6, 8),
        ChargingStation("4", "E40 Drongen", "E40, Drongen", 51.0450, 3.6420, 7.8, 300, 0, 6),
    )

    override fun nearbyStations() = stations.sortedBy { it.distanceKm }
    override fun station(id: String) = stations.firstOrNull { it.id == id }
}
