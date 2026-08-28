package com.example.data.repository

import com.example.core.model.Promotion
import com.example.core.model.VehicleCategory
import kotlin.math.max
import kotlin.math.roundToInt

data class FareCalculationResult(
    val baseFare: Double,
    val distanceCharge: Double,
    val timeCharge: Double,
    val bookingFee: Double,
    val subtotal: Double,
    val surgeMultiplier: Double,
    val surgeAmount: Double,
    val discountAmount: Double,
    val totalFare: Double
)

object FareEngine {

    fun calculateFare(
        category: VehicleCategory,
        distanceKm: Double,
        durationMins: Int,
        surgeMultiplier: Double = 1.0,
        promotion: Promotion? = null
    ): FareCalculationResult {
        val baseFare = category.baseFare
        val distanceCharge = distanceKm * category.perKmRate
        val timeCharge = durationMins * category.perMinuteRate
        val bookingFee = category.bookingFee
        
        val rawSubtotal = baseFare + distanceCharge + timeCharge + bookingFee
        val subtotal = max(category.minimumFare, rawSubtotal)
        
        val activeSurge = max(1.0, max(category.surgeMultiplier, surgeMultiplier))
        val surgedTotal = subtotal * activeSurge
        val surgeAmount = surgedTotal - subtotal

        var discount = 0.0
        if (promotion != null && promotion.isActive && surgedTotal >= promotion.minFare) {
            if (promotion.discountPercent > 0) {
                val calculated = (surgedTotal * (promotion.discountPercent / 100.0))
                discount = minOf(calculated, promotion.maxDiscount)
            } else if (promotion.fixedDiscount > 0.0) {
                discount = minOf(promotion.fixedDiscount, promotion.maxDiscount)
            }
        }

        val totalFare = max(category.minimumFare, surgedTotal - discount)

        return FareCalculationResult(
            baseFare = round2(baseFare),
            distanceCharge = round2(distanceCharge),
            timeCharge = round2(timeCharge),
            bookingFee = round2(bookingFee),
            subtotal = round2(subtotal),
            surgeMultiplier = activeSurge,
            surgeAmount = round2(surgeAmount),
            discountAmount = round2(discount),
            totalFare = (totalFare / 10.0).roundToInt() * 10.0 // Round to nearest 10 KES for East African standard
        )
    }

    private fun round2(value: Double): Double {
        return (value * 100.0).roundToInt() / 100.0
    }
}
