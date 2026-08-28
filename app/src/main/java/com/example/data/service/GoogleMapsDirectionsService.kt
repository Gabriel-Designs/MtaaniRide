package com.example.data.service

import android.content.Context
import android.util.Log
import com.example.core.model.LocationPoint
import com.example.core.model.RealTimeTrafficResult
import com.example.core.model.TrafficCondition
import com.example.data.repository.NairobiGeospatialEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Service that interfaces with Google Maps Directions API to fetch real-time
 * road distance, live traffic conditions, traffic delay, and route polylines.
 * Includes a realistic Nairobi metropolitan traffic telemetry fallback for offline/sandbox use.
 */
class GoogleMapsDirectionsService(
    private val context: Context? = null
) {
    private val TAG = "GoogleMapsDirections"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    // API Key retrieval: uses manifest metadata or test key
    private var apiKey: String = "AIzaSyDummyMtaaniKeyForNairobiTransitSDK990"

    init {
        try {
            if (context != null) {
                val appInfo = context.packageManager.getApplicationInfo(
                    context.packageName,
                    android.content.pm.PackageManager.GET_META_DATA
                )
                val key = appInfo.metaData?.getString("com.google.android.geo.API_KEY")
                if (!key.isNullOrBlank()) {
                    apiKey = key
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Using default maps key: ${e.message}")
        }
    }

    /**
     * Calculates real-time traffic and directions between pickup and destination.
     */
    suspend fun getRealTimeTrafficRoute(
        origin: LocationPoint,
        destination: LocationPoint
    ): RealTimeTrafficResult = withContext(Dispatchers.IO) {
        // Attempt Google Maps Directions API call
        val apiResult = queryGoogleMapsDirectionsApi(origin, destination)
        if (apiResult != null) {
            return@withContext apiResult
        }

        // High-fidelity fallback model for Nairobi traffic
        return@withContext calculateNairobiTrafficModel(origin, destination)
    }

    private fun queryGoogleMapsDirectionsApi(
        origin: LocationPoint,
        dest: LocationPoint
    ): RealTimeTrafficResult? {
        return try {
            val url = "https://maps.googleapis.com/maps/api/directions/json?" +
                    "origin=${origin.latitude},${origin.longitude}" +
                    "&destination=${dest.latitude},${dest.longitude}" +
                    "&mode=driving" +
                    "&departure_time=now" +
                    "&traffic_model=best_guess" +
                    "&key=$apiKey"

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return null

            val json = JSONObject(body)
            val status = json.optString("status")

            if (status != "OK") {
                Log.w(TAG, "Google Maps Directions API status: $status")
                return null
            }

            val routes = json.optJSONArray("routes") ?: return null
            if (routes.length() == 0) return null

            val route = routes.getJSONObject(0)
            val summary = route.optString("summary", "Nairobi Arterial Route")
            val legs = route.optJSONArray("legs") ?: return null
            if (legs.length() == 0) return null

            val leg = legs.getJSONObject(0)
            val distanceMeters = leg.optJSONObject("distance")?.optDouble("value") ?: 0.0
            val distanceKm = (distanceMeters / 1000.0 * 10.0).roundToInt() / 10.0

            val durationSec = leg.optJSONObject("duration")?.optInt("value") ?: 0
            val standardMins = max(2, (durationSec / 60.0).roundToInt())

            // Real-time traffic duration (only present when departure_time is provided)
            val durationTrafficSec = if (leg.has("duration_in_traffic")) {
                leg.getJSONObject("duration_in_traffic").optInt("value", durationSec)
            } else {
                durationSec
            }
            val trafficMins = max(standardMins, (durationTrafficSec / 60.0).roundToInt())
            val delayMins = max(0, trafficMins - standardMins)

            val delayFraction = if (standardMins > 0) delayMins.toDouble() / standardMins.toDouble() else 0.0

            val condition = when {
                delayFraction >= 0.55 || delayMins >= 14 -> TrafficCondition.SEVERE
                delayFraction >= 0.28 || delayMins >= 7 -> TrafficCondition.HEAVY
                delayFraction >= 0.12 || delayMins >= 3 -> TrafficCondition.MODERATE
                else -> TrafficCondition.FREE_FLOW
            }

            val overviewPoly = route.optJSONObject("overview_polyline")?.optString("points")
            val decodedPoints = if (!overviewPoly.isNullOrBlank()) {
                decodePolyline(overviewPoly)
            } else {
                NairobiGeospatialEngine.generateRouteWaypoints(origin, dest, 12)
            }

            val corridor = if (summary.isNotBlank()) "via $summary" else "via Nairobi Main Corridor"

            RealTimeTrafficResult(
                origin = origin,
                destination = dest,
                roadDistanceKm = max(0.8, distanceKm),
                standardDurationMinutes = standardMins,
                trafficDurationMinutes = trafficMins,
                trafficDelayMinutes = delayMins,
                trafficCondition = condition,
                corridorSummary = corridor,
                congestionFactor = 1.0 + delayFraction,
                isLiveFromGoogleMaps = true,
                polylinePoints = decodedPoints
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed calling Google Directions API: ${e.message}")
            null
        }
    }

    /**
     * Precision Nairobi Urban Traffic Engine:
     * Models real-world Nairobi traffic corridors (Waiyaki Way, Uhuru Hwy, Thika Rd, Mombasa Rd, Ngong Rd)
     * based on time of day, day of week, and Nairobi peak congestion curves.
     */
    fun calculateNairobiTrafficModel(
        origin: LocationPoint,
        dest: LocationPoint
    ): RealTimeTrafficResult {
        val roadDist = NairobiGeospatialEngine.calculateRoadDistanceKm(origin, dest)
        val standardDuration = NairobiGeospatialEngine.calculateDurationMinutes(roadDist)

        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val isWeekend = (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY)

        // Identify corridor based on origin / dest names
        val combinedText = "${origin.name} ${origin.address} ${dest.name} ${dest.address}".lowercase()
        val corridor = when {
            combinedText.contains("westlands") && combinedText.contains("cbd") -> "via Waiyaki Way Express Corridor"
            combinedText.contains("cbd") || combinedText.contains("upper hill") -> "via Uhuru Highway & Kencom Interchange"
            combinedText.contains("jkia") || combinedText.contains("embakasi") -> "via Mombasa Road & Nairobi Expressway"
            combinedText.contains("kasarani") || combinedText.contains("thika") -> "via Thika Superhighway"
            combinedText.contains("kilimani") || combinedText.contains("karen") -> "via Ngong Road & Yaya Link"
            combinedText.contains("gigiri") || combinedText.contains("parklands") -> "via Limuru Road & Ring Road Parklands"
            combinedText.contains("eastleigh") -> "via General Waruinge & Juja Road"
            else -> "via Nairobi Ring Road Arterials"
        }

        // Time-based traffic congestion multiplier
        val congestionMultiplier: Double
        val condition: TrafficCondition
        val summaryNote: String

        if (!isWeekend) {
            when (hour) {
                in 7..9 -> {
                    // Morning Peak
                    congestionMultiplier = 1.62
                    condition = TrafficCondition.HEAVY
                    summaryNote = "Heavy morning commute congestion"
                }
                10, 11 -> {
                    congestionMultiplier = 1.18
                    condition = TrafficCondition.MODERATE
                    summaryNote = "Moderate mid-morning flow"
                }
                in 12..14 -> {
                    // Lunchtime rush in business nodes
                    congestionMultiplier = 1.30
                    condition = TrafficCondition.MODERATE
                    summaryNote = "Commercial district lunch traffic"
                }
                15, 16 -> {
                    congestionMultiplier = 1.22
                    condition = TrafficCondition.MODERATE
                    summaryNote = "Building afternoon transit flow"
                }
                in 17..19 -> {
                    // Nairobi Evening Super-Peak
                    congestionMultiplier = 1.78
                    condition = TrafficCondition.SEVERE
                    summaryNote = "Severe evening rush hour gridlock"
                }
                20, 21 -> {
                    congestionMultiplier = 1.35
                    condition = TrafficCondition.MODERATE
                    summaryNote = "Clearing evening rush traffic"
                }
                else -> {
                    // Night & Early Morning Free-Flow
                    congestionMultiplier = 1.02
                    condition = TrafficCondition.FREE_FLOW
                    summaryNote = "Smooth, free-flowing traffic"
                }
            }
        } else {
            // Weekend traffic profile
            when (hour) {
                in 13..18 -> {
                    congestionMultiplier = 1.25
                    condition = TrafficCondition.MODERATE
                    summaryNote = "Weekend shopping & mall traffic"
                }
                in 21..24, 1, 2 -> {
                    congestionMultiplier = 1.40
                    condition = TrafficCondition.MODERATE
                    summaryNote = "Nightlife hotspot activity"
                }
                else -> {
                    congestionMultiplier = 1.0
                    condition = TrafficCondition.FREE_FLOW
                    summaryNote = "Clear weekend traffic"
                }
            }
        }

        val trafficDurationMins = max(standardDuration, (standardDuration * congestionMultiplier).roundToInt())
        val delayMins = max(0, trafficDurationMins - standardDuration)

        val polyline = NairobiGeospatialEngine.generateRouteWaypoints(origin, dest, stepsCount = 14)

        return RealTimeTrafficResult(
            origin = origin,
            destination = dest,
            roadDistanceKm = roadDist,
            standardDurationMinutes = standardDuration,
            trafficDurationMinutes = trafficDurationMins,
            trafficDelayMinutes = delayMins,
            trafficCondition = condition,
            corridorSummary = "$corridor ($summaryNote)",
            congestionFactor = congestionMultiplier,
            isLiveFromGoogleMaps = false,
            polylinePoints = polyline
        )
    }

    /**
     * Decodes standard Google Maps encoded polyline algorithm into coordinate points
     */
    private fun decodePolyline(encoded: String): List<LocationPoint> {
        val poly = ArrayList<LocationPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0
        var pointCount = 0

        try {
            while (index < len) {
                var b: Int
                var shift = 0
                var result = 0
                do {
                    b = encoded[index++].code - 63
                    result = result or (b and 0x1f shl shift)
                    shift += 5
                } while (b >= 0x20)
                val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
                lat += dlat

                shift = 0
                result = 0
                do {
                    b = encoded[index++].code - 63
                    result = result or (b and 0x1f shl shift)
                    shift += 5
                } while (b >= 0x20)
                val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
                lng += dlng

                val pLat = lat.toDouble() / 1E5
                val pLng = lng.toDouble() / 1E5
                poly.add(
                    LocationPoint(
                        name = "Step $pointCount",
                        address = "Nairobi Route",
                        latitude = pLat,
                        longitude = pLng,
                        placeId = "poly_$pointCount"
                    )
                )
                pointCount++
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding polyline: ${e.message}")
        }
        return poly
    }
}
