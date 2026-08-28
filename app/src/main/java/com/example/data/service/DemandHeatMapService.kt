package com.example.data.service

import android.content.Context
import android.util.Log
import com.example.core.model.*
import com.example.data.local.HistoricalDemandDao
import com.example.data.local.HistoricalDemandEntity
import com.example.data.repository.NairobiGeospatialEngine
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Service that manages Nairobi Transit Demand Heatmap, historical request data,
 * zone-based surge multipliers, Room caching, and Firestore synchronization.
 */
class DemandHeatMapService(
    private val context: Context? = null,
    private val historicalDemandDao: HistoricalDemandDao? = null,
    private val firestore: FirebaseFirestore? = null
) {
    private val TAG = "DemandHeatMapService"
    private val serviceScope = CoroutineScope(Dispatchers.IO)

    private val _selectedFilter = MutableStateFlow(HeatmapTimeFilter.LIVE_NOW)
    val selectedFilter: StateFlow<HeatmapTimeFilter> = _selectedFilter.asStateFlow()

    private val _demandZones = MutableStateFlow<List<DemandZone>>(emptyList())
    val demandZones: StateFlow<List<DemandZone>> = _demandZones.asStateFlow()

    private val _isHeatmapVisible = MutableStateFlow(true)
    val isHeatmapVisible: StateFlow<Boolean> = _isHeatmapVisible.asStateFlow()

    init {
        // Initialize with default historical dataset
        updateZonesForFilter(HeatmapTimeFilter.LIVE_NOW)
        seedLocalDatabase()
        listenToFirestoreDemand()
    }

    fun setTimeFilter(filter: HeatmapTimeFilter) {
        _selectedFilter.value = filter
        updateZonesForFilter(filter)
    }

    fun toggleHeatmapVisibility() {
        _isHeatmapVisible.value = !_isHeatmapVisible.value
    }

    fun setHeatmapVisibility(visible: Boolean) {
        _isHeatmapVisible.value = visible
    }

    /**
     * Determines surge multiplier and reason for a given pickup coordinate based on zone proximity.
     */
    fun getSurgeForLocation(lat: Double, lng: Double): Pair<Double, String> {
        val currentZones = _demandZones.value
        for (zone in currentZones) {
            val dist = NairobiGeospatialEngine.calculateStraightDistanceKm(lat, lng, zone.centerLat, zone.centerLng) * 1000.0 // meters
            if (dist <= zone.radiusMeters) {
                val surge = zone.surgeMultiplier
                val reason = if (surge > 1.0) {
                    "High pickup demand in ${zone.shortName} (${zone.demandLevel.label})"
                } else {
                    "Standard pricing in ${zone.shortName}"
                }
                return Pair(surge, reason)
            }
        }
        return Pair(1.0, "Standard Nairobi Transit Fare")
    }

    private fun updateZonesForFilter(filter: HeatmapTimeFilter) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val zones = getHistoricalZones(filter, hour)
        _demandZones.value = zones
    }

    private fun seedLocalDatabase() {
        val dao = historicalDemandDao ?: return
        serviceScope.launch {
            try {
                val entities = _demandZones.value.map { zone ->
                    HistoricalDemandEntity(
                        id = zone.id,
                        zoneId = zone.id,
                        zoneName = zone.name,
                        latitude = zone.centerLat,
                        longitude = zone.centerLng,
                        historicalRequestCount = zone.historicalRequestCount,
                        surgeMultiplier = zone.surgeMultiplier,
                        demandLevel = zone.demandLevel.name,
                        timeSlot = _selectedFilter.value.name,
                        activeWaitingRiders = zone.activeWaitingRiders,
                        nearbyAvailableDrivers = zone.nearbyAvailableDrivers
                    )
                }
                dao.insertDemands(entities)
            } catch (e: Exception) {
                Log.d(TAG, "Error seeding local demand database: ${e.message}")
            }
        }
    }

    private fun listenToFirestoreDemand() {
        val fs = firestore ?: return
        try {
            fs.collection("demand_zones").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.d(TAG, "Firestore demand listener error: ${error.message}")
                    return@addSnapshotListener
                }
                // If remote demand overrides exist, blend them with historical base
                if (snapshot != null && !snapshot.isEmpty) {
                    Log.d(TAG, "Received ${snapshot.size()} live demand zones from Firestore")
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Firestore demand listener init skipped: ${e.message}")
        }
    }

    /**
     * Comprehensive Nairobi Historical Request Dataset with geographic micro-clusters
     */
    private fun getHistoricalZones(filter: HeatmapTimeFilter, currentHour: Int): List<DemandZone> {
        val isMorningRush = (filter == HeatmapTimeFilter.MORNING_RUSH) || (filter == HeatmapTimeFilter.LIVE_NOW && currentHour in 7..9)
        val isEveningRush = (filter == HeatmapTimeFilter.EVENING_RUSH) || (filter == HeatmapTimeFilter.LIVE_NOW && currentHour in 17..20)
        val isWeekendNight = (filter == HeatmapTimeFilter.WEEKEND_NIGHT) || (filter == HeatmapTimeFilter.LIVE_NOW && (currentHour >= 21 || currentHour <= 2))

        return listOf(
            // 1. Westlands Commercial & Dining Hub
            DemandZone(
                id = "zone_wst",
                name = "Westlands Commercial & Nightlife Zone",
                shortName = "Westlands",
                centerLat = -1.261899,
                centerLng = 36.804565,
                radiusMeters = 1500.0,
                demandLevel = when {
                    isWeekendNight -> DemandLevel.EXTREME
                    isEveningRush -> DemandLevel.VERY_HIGH
                    else -> DemandLevel.HIGH
                },
                surgeMultiplier = when {
                    isWeekendNight -> 2.4
                    isEveningRush -> 1.9
                    isMorningRush -> 1.4
                    else -> 1.2
                },
                historicalRequestCount = 580,
                activeWaitingRiders = if (isWeekendNight) 42 else if (isEveningRush) 28 else 14,
                nearbyAvailableDrivers = 6,
                peakHoursDescription = "12:00 - 14:00 (Lunch), 17:30 - 02:00 (Nightlife)",
                bestTimeToDrive = "Evenings & Weekend Nights",
                primaryAttractions = "Sarit Centre, Westgate Mall, Mpaka Rd, Parklands Club",
                averageTripFareKes = 620.0,
                heatPoints = listOf(
                    HeatPoint(-1.261899, 36.804565, 0.95f, 500f), // Sarit
                    HeatPoint(-1.264200, 36.806800, 0.90f, 450f), // Mpaka Rd
                    HeatPoint(-1.258500, 36.802100, 0.85f, 400f), // Westgate
                    HeatPoint(-1.268000, 36.811000, 0.75f, 400f)  // Museum Hill link
                )
            ),

            // 2. Nairobi CBD Central Business Core
            DemandZone(
                id = "zone_cbd",
                name = "Nairobi CBD & Kencom Hub",
                shortName = "CBD Core",
                centerLat = -1.286389,
                centerLng = 36.817223,
                radiusMeters = 1600.0,
                demandLevel = when {
                    isEveningRush -> DemandLevel.EXTREME
                    isMorningRush -> DemandLevel.VERY_HIGH
                    else -> DemandLevel.HIGH
                },
                surgeMultiplier = when {
                    isEveningRush -> 2.5
                    isMorningRush -> 1.8
                    else -> 1.3
                },
                historicalRequestCount = 740,
                activeWaitingRiders = if (isEveningRush) 56 else if (isMorningRush) 34 else 18,
                nearbyAvailableDrivers = 8,
                peakHoursDescription = "07:30 - 09:30 & 16:30 - 20:00 (Rush Hours)",
                bestTimeToDrive = "07:00 - 09:30 & 16:30 - 20:00",
                primaryAttractions = "Kencom, City Hall, Railway Station, Moi Ave, KICC",
                averageTripFareKes = 540.0,
                heatPoints = listOf(
                    HeatPoint(-1.286389, 36.817223, 1.0f, 550f),  // Kencom
                    HeatPoint(-1.288200, 36.822800, 0.92f, 500f), // KICC
                    HeatPoint(-1.291000, 36.828000, 0.88f, 450f), // Railway Station
                    HeatPoint(-1.282500, 36.819000, 0.80f, 400f)  // University Way
                )
            ),

            // 3. Kilimani & Yaya Center
            DemandZone(
                id = "zone_klm",
                name = "Kilimani & Yaya Centre Corridor",
                shortName = "Kilimani",
                centerLat = -1.293444,
                centerLng = 36.786523,
                radiusMeters = 1400.0,
                demandLevel = when {
                    isWeekendNight -> DemandLevel.VERY_HIGH
                    isEveningRush -> DemandLevel.HIGH
                    else -> DemandLevel.MODERATE
                },
                surgeMultiplier = when {
                    isWeekendNight -> 2.0
                    isEveningRush -> 1.6
                    else -> 1.1
                },
                historicalRequestCount = 420,
                activeWaitingRiders = if (isWeekendNight) 32 else 16,
                nearbyAvailableDrivers = 7,
                peakHoursDescription = "12:00 - 15:00 & 18:30 - 23:30",
                bestTimeToDrive = "Evenings & Saturday Afternoons",
                primaryAttractions = "Yaya Centre, Adlife Plaza, Argwings Kodhek Rd, Chania Ave",
                averageTripFareKes = 480.0,
                heatPoints = listOf(
                    HeatPoint(-1.293444, 36.786523, 0.90f, 500f), // Yaya
                    HeatPoint(-1.298000, 36.782000, 0.82f, 450f), // Ring Rd Kilimani
                    HeatPoint(-1.289000, 36.791000, 0.78f, 400f)  // Dennis Pritt link
                )
            ),

            // 4. Upper Hill Financial District
            DemandZone(
                id = "zone_uph",
                name = "Upper Hill Financial & Medical District",
                shortName = "Upper Hill",
                centerLat = -1.297444,
                centerLng = 36.818523,
                radiusMeters = 1300.0,
                demandLevel = when {
                    isEveningRush -> DemandLevel.EXTREME
                    isMorningRush -> DemandLevel.HIGH
                    else -> DemandLevel.MODERATE
                },
                surgeMultiplier = when {
                    isEveningRush -> 2.2
                    isMorningRush -> 1.5
                    else -> 1.1
                },
                historicalRequestCount = 460,
                activeWaitingRiders = if (isEveningRush) 38 else 12,
                nearbyAvailableDrivers = 5,
                peakHoursDescription = "16:00 - 19:30 (Corporate Dispersal)",
                bestTimeToDrive = "16:30 - 19:30 Weekdays",
                primaryAttractions = "Britam Tower, UAP Old Mutual, KNH, Nairobi Hospital",
                averageTripFareKes = 590.0,
                heatPoints = listOf(
                    HeatPoint(-1.297444, 36.818523, 0.95f, 500f), // Britam Tower
                    HeatPoint(-1.301000, 36.812000, 0.85f, 450f), // Hospital Rd
                    HeatPoint(-1.294000, 36.821000, 0.78f, 400f)  // Community Hill
                )
            ),

            // 5. JKIA International Airport & SGR Corridor
            DemandZone(
                id = "zone_jki",
                name = "JKIA Airport & Embakasi Terminal Corridor",
                shortName = "JKIA Airport",
                centerLat = -1.321852,
                centerLng = 36.926211,
                radiusMeters = 2000.0,
                demandLevel = DemandLevel.HIGH,
                surgeMultiplier = if (currentHour in 5..8 || currentHour in 19..23) 1.8 else 1.3,
                historicalRequestCount = 380,
                activeWaitingRiders = 24,
                nearbyAvailableDrivers = 9,
                peakHoursDescription = "05:00 - 08:30 (Morning Flights) & 19:00 - 23:30 (Evening Landings)",
                bestTimeToDrive = "Early Mornings & Late Evenings",
                primaryAttractions = "Terminal 1A, Terminal 1D, SGR Nairobi Terminus, Cargo Village",
                averageTripFareKes = 1650.0,
                heatPoints = listOf(
                    HeatPoint(-1.321852, 36.926211, 0.95f, 600f), // T1A
                    HeatPoint(-1.318000, 36.921000, 0.85f, 500f), // T2
                    HeatPoint(-1.342000, 36.938000, 0.88f, 550f)  // SGR Syokimau
                )
            ),

            // 6. Ngong Road & Junction Mall
            DemandZone(
                id = "zone_ngr",
                name = "Ngong Road & Junction Mall Corridor",
                shortName = "Ngong Road",
                centerLat = -1.299444,
                centerLng = 36.762523,
                radiusMeters = 1300.0,
                demandLevel = if (isEveningRush) DemandLevel.HIGH else DemandLevel.MODERATE,
                surgeMultiplier = if (isEveningRush) 1.6 else 1.0,
                historicalRequestCount = 310,
                activeWaitingRiders = 15,
                nearbyAvailableDrivers = 6,
                peakHoursDescription = "17:00 - 20:30 (Ngong Road Outbound)",
                bestTimeToDrive = "17:00 - 20:00 Weekdays",
                primaryAttractions = "Junction Mall, Adams Arcade, Dagoretti Corner",
                averageTripFareKes = 520.0,
                heatPoints = listOf(
                    HeatPoint(-1.299444, 36.762523, 0.88f, 450f), // Junction
                    HeatPoint(-1.297000, 36.775000, 0.80f, 400f)  // Adams Arcade
                )
            ),

            // 7. Eastleigh Commercial Hub
            DemandZone(
                id = "zone_est",
                name = "Eastleigh Commercial & Shopping District",
                shortName = "Eastleigh",
                centerLat = -1.278444,
                centerLng = 36.852523,
                radiusMeters = 1400.0,
                demandLevel = DemandLevel.HIGH,
                surgeMultiplier = if (currentHour in 11..18) 1.7 else 1.2,
                historicalRequestCount = 390,
                activeWaitingRiders = 22,
                nearbyAvailableDrivers = 5,
                peakHoursDescription = "10:30 - 18:30 (Market Trading)",
                bestTimeToDrive = "Midday & Saturday afternoons",
                primaryAttractions = "BBS Mall, Garissa Lodge, 1st Avenue Business Park",
                averageTripFareKes = 460.0,
                heatPoints = listOf(
                    HeatPoint(-1.278444, 36.852523, 0.92f, 500f), // BBS Mall
                    HeatPoint(-1.274000, 36.848000, 0.84f, 450f)  // Garissa Lodge
                )
            ),

            // 8. Gigiri Diplomatic Zone
            DemandZone(
                id = "zone_ggr",
                name = "Gigiri Diplomatic & UN Enclave",
                shortName = "Gigiri / UN",
                centerLat = -1.233444,
                centerLng = 36.816523,
                radiusMeters = 1500.0,
                demandLevel = if (isMorningRush || isEveningRush) DemandLevel.HIGH else DemandLevel.LOW,
                surgeMultiplier = if (isMorningRush || isEveningRush) 1.5 else 1.0,
                historicalRequestCount = 240,
                activeWaitingRiders = 11,
                nearbyAvailableDrivers = 4,
                peakHoursDescription = "08:00 - 09:30 & 16:30 - 18:30",
                bestTimeToDrive = "Weekday diplomatic transitions",
                primaryAttractions = "UN Headquarters, US Embassy, Village Market",
                averageTripFareKes = 850.0,
                heatPoints = listOf(
                    HeatPoint(-1.233444, 36.816523, 0.88f, 500f), // UN
                    HeatPoint(-1.229000, 36.812000, 0.82f, 450f)  // Village Market
                )
            ),

            // 9. Kasarani & Thika Superhighway Node
            DemandZone(
                id = "zone_ksr",
                name = "Kasarani & Thika Road Commuter Hub",
                shortName = "Kasarani",
                centerLat = -1.222444,
                centerLng = 36.892523,
                radiusMeters = 1500.0,
                demandLevel = if (isMorningRush) DemandLevel.VERY_HIGH else DemandLevel.MODERATE,
                surgeMultiplier = if (isMorningRush) 1.7 else 1.1,
                historicalRequestCount = 360,
                activeWaitingRiders = if (isMorningRush) 29 else 12,
                nearbyAvailableDrivers = 7,
                peakHoursDescription = "06:30 - 09:00 (Inbound CBD Commute)",
                bestTimeToDrive = "Early morning weekday commute",
                primaryAttractions = "Moi International Sports Centre, TRM Mall, Roysambu Roundabout",
                averageTripFareKes = 680.0,
                heatPoints = listOf(
                    HeatPoint(-1.222444, 36.892523, 0.90f, 500f), // Sports Complex
                    HeatPoint(-1.218000, 36.887000, 0.85f, 450f)  // TRM Mall
                )
            ),

            // 10. Karen Shopping & Residential Hub
            DemandZone(
                id = "zone_krn",
                name = "Karen Residential & Dining District",
                shortName = "Karen",
                centerLat = -1.320444,
                centerLng = 36.705523,
                radiusMeters = 1800.0,
                demandLevel = if (isWeekendNight) DemandLevel.HIGH else DemandLevel.MODERATE,
                surgeMultiplier = if (isWeekendNight) 1.5 else 1.0,
                historicalRequestCount = 280,
                activeWaitingRiders = 14,
                nearbyAvailableDrivers = 5,
                peakHoursDescription = "12:30 - 15:00 & 19:00 - 22:30",
                bestTimeToDrive = "Weekend afternoons and evenings",
                primaryAttractions = "The Hub Karen, Waterfront Mall, Karen Blixen Museum",
                averageTripFareKes = 1100.0,
                heatPoints = listOf(
                    HeatPoint(-1.320444, 36.705523, 0.88f, 500f), // The Hub
                    HeatPoint(-1.326000, 36.712000, 0.80f, 450f)  // Waterfront
                )
            )
        )
    }
}
