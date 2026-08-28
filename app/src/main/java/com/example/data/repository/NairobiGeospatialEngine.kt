package com.example.data.repository

import com.example.core.model.LocationPoint
import kotlin.math.*

object NairobiGeospatialEngine {

    val POPULAR_PLACES = listOf(
        LocationPoint("Westlands (Sarit Centre)", "Mpaka Rd, Westlands, Nairobi", -1.261899, 36.804565, "pl_wst_sarit"),
        LocationPoint("Nairobi CBD (Kencom)", "Kenyatta Ave & Moi Ave, Nairobi", -1.286389, 36.817223, "pl_cbd_kencom"),
        LocationPoint("JKIA Airport (Terminal 1A)", "Airport North Rd, Embakasi, Nairobi", -1.321852, 36.926211, "pl_emb_jkia"),
        LocationPoint("Kilimani (Yaya Centre)", "Argwings Kodhek Rd, Kilimani, Nairobi", -1.293444, 36.786523, "pl_klm_yaya"),
        LocationPoint("Upper Hill (Britam Tower)", "Hospital Rd, Upper Hill, Nairobi", -1.297444, 36.818523, "pl_uph_britam"),
        LocationPoint("Karen (The Hub)", "Dagoretti Rd, Karen, Nairobi", -1.320444, 36.705523, "pl_krn_hub"),
        LocationPoint("Gigiri (UN Headquarters)", "United Nations Ave, Gigiri, Nairobi", -1.233444, 36.816523, "pl_ggr_un"),
        LocationPoint("Kasarani (Moi Sports Centre)", "Thika Superhighway, Kasarani, Nairobi", -1.222444, 36.892523, "pl_ksr_sport"),
        LocationPoint("Lavington (Lavington Mall)", "James Gichuru Rd, Lavington, Nairobi", -1.278444, 36.768523, "pl_lvg_mall"),
        LocationPoint("Ngong Road (Junction Mall)", "Ngong Rd, Dagoretti Corner, Nairobi", -1.299444, 36.762523, "pl_ngr_junction"),
        LocationPoint("Eastleigh (BBS Mall)", "General Waruinge St, Eastleigh, Nairobi", -1.278444, 36.852523, "pl_est_bbs"),
        LocationPoint("Parklands (Aga Khan Hospital)", "3rd Parklands Ave, Parklands, Nairobi", -1.258444, 36.822523, "pl_pkl_agakhan")
    )

    fun searchPlaces(query: String): List<LocationPoint> {
        if (query.isBlank()) return POPULAR_PLACES.take(6)
        val cleanQuery = query.trim().lowercase()
        val matches = POPULAR_PLACES.filter {
            it.name.lowercase().contains(cleanQuery) || it.address.lowercase().contains(cleanQuery)
        }
        if (matches.isNotEmpty()) return matches

        // Dynamic fallback matching any search string with reasonable simulated coords around Nairobi
        val hash = cleanQuery.hashCode()
        val latOffset = (hash % 100) / 1500.0
        val lngOffset = ((hash / 100) % 100) / 1500.0
        return listOf(
            LocationPoint(
                name = query.replaceFirstChar { it.uppercase() },
                address = "$query, Nairobi County, Kenya",
                latitude = -1.286389 + latOffset,
                longitude = 36.817223 + lngOffset,
                placeId = "dyn_${abs(hash)}"
            )
        )
    }

    fun calculateStraightDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0 // Earth radius in km
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    /**
     * Calculates realistic road driving distance with urban winding factor (1.32x)
     */
    fun calculateRoadDistanceKm(origin: LocationPoint, dest: LocationPoint): Double {
        val straight = calculateStraightDistanceKm(origin.latitude, origin.longitude, dest.latitude, dest.longitude)
        val roadDist = max(1.2, straight * 1.32)
        return (roadDist * 10).roundToInt() / 10.0
    }

    /**
     * Calculates estimated travel duration with Nairobi urban traffic profile
     */
    fun calculateDurationMinutes(distanceKm: Double): Int {
        // Average urban speed ~24 km/h plus base intersection delay
        val minutes = (distanceKm / 24.0 * 60) + 3
        return max(4, minutes.roundToInt())
    }

    /**
     * Interpolates smooth waypoints along the route for realistic GPS tracking & canvas rendering
     */
    fun generateRouteWaypoints(origin: LocationPoint, dest: LocationPoint, stepsCount: Int = 12): List<LocationPoint> {
        val list = mutableListOf<LocationPoint>()
        for (i in 0..stepsCount) {
            val fraction = i.toDouble() / stepsCount.toDouble()
            val lat = origin.latitude + (dest.latitude - origin.latitude) * fraction
            val lng = origin.longitude + (dest.longitude - origin.longitude) * fraction
            
            // Add subtle road curvature curve
            val curveFactor = sin(fraction * Math.PI) * 0.003
            list.add(
                LocationPoint(
                    name = "Waypoint $i",
                    address = "En route",
                    latitude = lat + curveFactor,
                    longitude = lng + (curveFactor * 0.5),
                    placeId = "wp_$i"
                )
            )
        }
        return list
    }
}
