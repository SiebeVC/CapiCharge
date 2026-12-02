package be.capicharge.data

data class ChargingStation(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,
    val maxPowerKw: Int,
    val availableConnectors: Int,
    val totalConnectors: Int,
)
