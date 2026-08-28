package com.example.data.service

import com.example.core.model.*
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Service that calculates real-time fare estimates based on:
 * 1. Road distance (kilometers)
 * 2. Real-time traffic conditions from Google Maps Directions API (standard duration vs duration in traffic)
 * 3. Dynamic surge pricing factors derived from historical and real-time pickup demand
 * 4. Transparent itemized breakdown before the rider confirms the trip.
 */
class RealTimeFareService(
    private val directionsService: GoogleMapsDirectionsService,
    private val demandHeatMapService: DemandHeatMapService
) {

    /**
     * Computes full real-time fare estimate with Google Maps traffic and surge factors.
     */
    suspend fun calculateRealTimeFare(
        category: VehicleCategory,
        pickup: LocationPoint,
        destination: LocationPoint,
        promotion: Promotion? = null
    ): RealTimeFareEstimate {
        // 1. Fetch real-time traffic conditions via Google Maps Directions API
        val trafficResult = directionsService.getRealTimeTrafficRoute(pickup, destination)

        // 2. Query dynamic demand and surge factor for pickup zone
        val (zoneSurge, surgeReason) = demandHeatMapService.getSurgeForLocation(pickup.latitude, pickup.longitude)

        // 3. Compute active surge multiplier (category surge vs zone demand surge)
        val activeSurgeMultiplier = max(1.0, max(category.surgeMultiplier, zoneSurge))

        // 4. Calculate core rates
        val baseFare = category.baseFare
        val distanceCharge = round2(trafficResult.roadDistanceKm * category.perKmRate)
        val timeCharge = round2(trafficResult.trafficDurationMinutes * category.perMinuteRate)
        val bookingFee = category.bookingFee

        // 5. Traffic Congestion Surcharge
        // Drivers in Nairobi face fuel consumption and lost opportunity costs during heavy/severe gridlocks.
        // We compute transparent delay compensation when traffic delay exceeds 4 minutes.
        val trafficCongestionSurcharge = if (trafficResult.trafficDelayMinutes >= 4) {
            val surchargeRate = category.perMinuteRate * 0.75
            round2(trafficResult.trafficDelayMinutes * surchargeRate)
        } else {
            0.0
        }

        val rawSubtotal = baseFare + distanceCharge + timeCharge + trafficCongestionSurcharge + bookingFee
        val subtotal = max(category.minimumFare, round2(rawSubtotal))

        // 6. Apply Surge Multiplier
        val surgedSubtotal = subtotal * activeSurgeMultiplier
        val surgeAmount = round2(surgedSubtotal - subtotal)

        // 7. Calculate Promotional Discount if active
        var discountAmount = 0.0
        if (promotion != null && promotion.isActive && surgedSubtotal >= promotion.minFare) {
            discountAmount = if (promotion.discountPercent > 0) {
                val calc = surgedSubtotal * (promotion.discountPercent / 100.0)
                minOf(calc, promotion.maxDiscount)
            } else if (promotion.fixedDiscount > 0.0) {
                minOf(promotion.fixedDiscount, promotion.maxDiscount)
            } else {
                0.0
            }
        }
        discountAmount = round2(discountAmount)

        // 8. Total Fare rounded to nearest 10 KES standard
        val totalUnrounded = max(category.minimumFare, surgedSubtotal - discountAmount)
        val finalTotal = (totalUnrounded / 10.0).roundToInt() * 10.0

        // Estimated driver arrival ETA based on category and traffic
        val etaDelay = if (trafficResult.trafficCondition == TrafficCondition.HEAVY || trafficResult.trafficCondition == TrafficCondition.SEVERE) 2 else 0
        val finalEta = max(2, category.etaMinutes + etaDelay)

        return RealTimeFareEstimate(
            category = category,
            trafficResult = trafficResult,
            baseFare = baseFare,
            distanceCharge = distanceCharge,
            timeCharge = timeCharge,
            trafficCongestionSurcharge = trafficCongestionSurcharge,
            bookingFee = bookingFee,
            subtotal = subtotal,
            surgeMultiplier = activeSurgeMultiplier,
            surgeAmount = surgeAmount,
            surgeReason = if (activeSurgeMultiplier > 1.0) surgeReason else "Standard rates in effect",
            discountAmount = discountAmount,
            couponCode = promotion?.code,
            totalFare = finalTotal,
            estimatedPickupEtaMinutes = finalEta
        )
    }

    private fun round2(v: Double): Double {
        return (v * 100.0).roundToInt() / 100.0
    }
}
