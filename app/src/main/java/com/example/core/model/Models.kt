package com.example.core.model

import java.util.UUID

enum class UserRole {
    RIDER,
    DRIVER,
    ADMIN
}

enum class DriverVerificationStatus {
    PENDING,
    UNDER_REVIEW,
    APPROVED,
    REJECTED,
    SUSPENDED,
    DEACTIVATED
}

enum class DocumentType {
    NATIONAL_ID,
    DRIVING_LICENSE,
    VEHICLE_INSURANCE,
    VEHICLE_REGISTRATION,
    VEHICLE_INSPECTION,
    POLICE_CLEARANCE
}

enum class DocumentStatus {
    PENDING,
    APPROVED,
    REJECTED,
    EXPIRED
}

data class DriverDocument(
    val id: String,
    val type: DocumentType,
    val title: String,
    val documentNumber: String = "",
    val expiryDate: String = "",
    val status: DocumentStatus = DocumentStatus.PENDING,
    val fileUrl: String = "",
    val uploadTimestamp: Long = System.currentTimeMillis(),
    val rejectionReason: String? = null
)

data class UserProfile(
    val id: String,
    val name: String,
    val phone: String,
    val email: String,
    val role: UserRole,
    val avatarUrl: String = "",
    val rating: Double = 4.9,
    val ratingsCount: Int = 18,
    val totalTrips: Int = 0,
    val referralCode: String = "MTAANI" + (1000..9999).random(),
    val emergencyContactName: String = "Kin Contact",
    val emergencyContactPhone: String = "+254 700 000 000",
    val isVerified: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class DriverProfile(
    val driverId: String,
    val fullName: String,
    val phone: String,
    val email: String,
    val nationalId: String,
    val licenseNumber: String,
    val vehicleMake: String,
    val vehicleModel: String,
    val vehicleYear: Int,
    val vehicleColor: String,
    val registrationPlate: String,
    val categoryId: String,
    val verificationStatus: DriverVerificationStatus = DriverVerificationStatus.APPROVED,
    val documents: List<DriverDocument> = emptyList(),
    val mpesaPayoutNumber: String = phone,
    val rating: Double = 4.88,
    val ratingsCount: Int = 142,
    val totalTrips: Int = 142,
    val acceptanceRate: Int = 94,
    val cancellationRate: Int = 2,
    val todayEarnings: Double = 3450.0,
    val totalEarnings: Double = 78900.0,
    val walletBalance: Double = 6800.0,
    val isOnline: Boolean = false,
    val currentLat: Double = -1.286389,
    val currentLng: Double = 36.817223,
    val heading: Float = 45f,
    val activeZone: String = "Nairobi Central"
)

data class VehicleCategory(
    val id: String,
    val name: String,
    val description: String,
    val capacity: Int,
    val baseFare: Double,
    val perKmRate: Double,
    val perMinuteRate: Double,
    val bookingFee: Double,
    val minimumFare: Double,
    val surgeMultiplier: Double = 1.0,
    val etaMinutes: Int = 4,
    val iconEmoji: String = "🚗",
    val isAvailable: Boolean = true
)

data class LocationPoint(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val placeId: String = ""
)

enum class TripStatus {
    REQUESTED,
    SEARCHING,
    DRIVER_ASSIGNED,
    DRIVER_ARRIVING,
    DRIVER_ARRIVED,
    TRIP_STARTED,
    TRIP_IN_PROGRESS,
    TRIP_COMPLETED,
    PAYMENT_PENDING,
    PAYMENT_COMPLETED,
    CANCELLED_BY_RIDER,
    CANCELLED_BY_DRIVER,
    CANCELLED_BY_SYSTEM,
    DISPUTED
}

enum class PaymentMethod {
    MPESA,
    CASH,
    WALLET
}

enum class PaymentStatus {
    PENDING,
    PROCESSING,
    SUCCESS,
    FAILED,
    CANCELLED,
    REFUNDED
}

data class Trip(
    val id: String,
    val riderId: String,
    val riderName: String,
    val riderPhone: String,
    val driverId: String = "",
    val driverName: String = "",
    val driverPhone: String = "",
    val driverRating: Double = 4.9,
    val driverAvatar: String = "",
    val vehiclePlate: String = "",
    val vehicleMakeModel: String = "",
    val vehicleColor: String = "",
    val categoryId: String,
    val categoryName: String,
    val vehicleCapacity: Int = 4,
    val pickup: LocationPoint,
    val destination: LocationPoint,
    val status: TripStatus = TripStatus.REQUESTED,
    val estimatedDistanceKm: Double,
    val estimatedDurationMins: Int,
    val baseFare: Double,
    val distanceCharge: Double,
    val timeCharge: Double,
    val bookingFee: Double,
    val surgeMultiplier: Double = 1.0,
    val discountAmount: Double = 0.0,
    val couponCode: String? = null,
    val estimatedFare: Double,
    val finalFare: Double = estimatedFare,
    val paymentMethod: PaymentMethod = PaymentMethod.MPESA,
    val paymentStatus: PaymentStatus = PaymentStatus.PENDING,
    val mpesaReceiptNumber: String? = null,
    val cancellationReason: String? = null,
    val shareToken: String = "TRIP-" + (100000..999999).random(),
    val sosAlertActive: Boolean = false,
    val riderRatingForDriver: Int? = null,
    val riderFeedback: String? = null,
    val riderCompliments: List<String> = emptyList(),
    val tipAmount: Double = 0.0,
    val driverRatingForRider: Int? = null,
    val driverFeedbackForRider: String? = null,
    val driverComplimentsForRider: List<String> = emptyList(),
    val driverCurrentLat: Double = pickup.latitude,
    val driverCurrentLng: Double = pickup.longitude,
    val createdAt: Long = System.currentTimeMillis(),
    val acceptedAt: Long? = null,
    val startedAt: Long? = null,
    val completedAt: Long? = null
)

enum class TransactionType {
    TRIP_PAYMENT,
    DRIVER_PAYOUT,
    PLATFORM_COMMISSION,
    BONUS_REWARD,
    REFUND,
    WALLET_TOPUP
}

data class WalletTransaction(
    val id: String,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val isCredit: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val referenceId: String = ""
)

enum class TicketStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED
}

data class SupportTicket(
    val id: String,
    val userId: String,
    val userName: String,
    val userRole: UserRole,
    val tripId: String? = null,
    val category: String,
    val subject: String,
    val message: String,
    val status: TicketStatus = TicketStatus.OPEN,
    val priority: String = "NORMAL",
    val agentNotes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null
)

data class Promotion(
    val code: String,
    val title: String,
    val description: String,
    val discountPercent: Int = 0,
    val fixedDiscount: Double = 0.0,
    val maxDiscount: Double = 300.0,
    val minFare: Double = 200.0,
    val expiresAt: String = "31 Dec 2026",
    val isActive: Boolean = true
)

data class ServiceZone(
    val id: String,
    val name: String,
    val city: String = "Nairobi",
    val activeDriversCount: Int = 12,
    val demandMultiplier: Double = 1.0,
    val isActive: Boolean = true
)

data class AuditLog(
    val id: String,
    val adminId: String,
    val adminName: String,
    val action: String,
    val targetResource: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class LoadingState(
    val isVisible: Boolean = false,
    val title: String = "Loading...",
    val message: String = "Please wait a moment",
    val cancelable: Boolean = false
)

sealed class AuthState {
    data object Unauthenticated : AuthState()
    data class Authenticated(
        val userId: String,
        val email: String,
        val displayName: String,
        val role: UserRole
    ) : AuthState()
    data class Error(val errorMessage: String) : AuthState()
}

/**
 * Real-time chat message between rider and driver for an active trip.
 */
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val tripId: String,
    val senderId: String,
    val senderName: String,
    val senderRole: UserRole,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val isQuickPreset: Boolean = false
)

enum class ScheduledRideStatus {
    SCHEDULED,
    MATCHING_DRIVER,
    DISPATCHED,
    CANCELLED,
    COMPLETED
}

/**
 * Scheduled ride request for future trips.
 */
data class ScheduledRide(
    val id: String = "sch_" + System.currentTimeMillis(),
    val riderId: String,
    val riderName: String,
    val riderPhone: String,
    val pickup: LocationPoint,
    val destination: LocationPoint,
    val scheduledEpochMillis: Long,
    val scheduledDateTimeText: String,
    val categoryId: String,
    val categoryName: String,
    val estimatedFare: Double,
    val estimatedDistanceKm: Double,
    val estimatedDurationMins: Int,
    val paymentMethod: PaymentMethod = PaymentMethod.MPESA,
    val status: ScheduledRideStatus = ScheduledRideStatus.SCHEDULED,
    val driverId: String? = null,
    val driverName: String? = null,
    val specialNotes: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Driver Daily Performance & Earnings Data
 */
data class DriverDailyEarnings(
    val dayOfWeek: String, // "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
    val dateFormatted: String, // "Aug 24"
    val grossFare: Double,
    val tipEarnings: Double,
    val netEarnings: Double,
    val tripsCompleted: Int,
    val hoursOnline: Double,
    val fuelCostEstimate: Double = 0.0,
    val peakHourEarnings: Double = 0.0,
    val targetGoal: Double = 5000.0
) {
    val dateLabel: String get() = dateFormatted
}

/**
 * Driver Weekly Summary & Performance Metrics
 */
data class DriverWeeklySummary(
    val weekLabel: String = "This Week (Aug 18 - Aug 24)",
    val totalGrossFares: Double,
    val totalTips: Double,
    val totalNetEarnings: Double,
    val platformFeeDeduction: Double,
    val totalTrips: Int,
    val totalHoursOnline: Double,
    val acceptanceRate: Int = 96,
    val cancellationRate: Int = 1,
    val averageCustomerRating: Double = 4.92,
    val dailyBreakdown: List<DriverDailyEarnings>,
    val comparisonWithLastWeekPercent: Double = 14.5,
    val bestEarningDay: String = "Friday"
)

enum class NetworkConnectionState {
    CONNECTED,
    DISCONNECTED,
    CONNECTING
}

/**
 * Demand Heatmap Models for Nairobi Transit Network
 */
enum class DemandLevel(val label: String, val colorHex: Long) {
    LOW("Low Demand", 0xFF4CAF50),
    MODERATE("Moderate Demand", 0xFFFFB300),
    HIGH("High Demand", 0xFFFF7043),
    VERY_HIGH("Surge Hotspot", 0xFFF44336),
    EXTREME("Extreme Surge", 0xFF9C27B0)
}

data class HeatPoint(
    val latitude: Double,
    val longitude: Double,
    val intensity: Float, // 0.0f to 1.0f
    val radiusMeters: Float = 750f
)

data class DemandZone(
    val id: String,
    val name: String,
    val shortName: String,
    val centerLat: Double,
    val centerLng: Double,
    val radiusMeters: Double = 1400.0,
    val demandLevel: DemandLevel,
    val surgeMultiplier: Double,
    val historicalRequestCount: Int,
    val activeWaitingRiders: Int,
    val nearbyAvailableDrivers: Int,
    val peakHoursDescription: String,
    val bestTimeToDrive: String,
    val primaryAttractions: String,
    val averageTripFareKes: Double,
    val heatPoints: List<HeatPoint> = emptyList()
)

enum class HeatmapTimeFilter(val label: String, val iconEmoji: String) {
    LIVE_NOW("Live Now", "⚡"),
    MORNING_RUSH("Morning Rush", "🌅"),
    EVENING_RUSH("Evening Peak", "🌆"),
    WEEKEND_NIGHT("Weekend Night", "🌃"),
    ALL_TIME("All-Time", "📊")
}

/**
 * Traffic Condition & Real-Time Directions API Models
 */
enum class TrafficCondition(val label: String, val emoji: String, val colorHex: Long) {
    FREE_FLOW("Smooth Traffic", "🟢", 0xFF00C853),
    MODERATE("Moderate Delay", "🟡", 0xFFFFB300),
    HEAVY("Heavy Congestion", "🟠", 0xFFFF6D00),
    SEVERE("Severe Gridlock", "🔴", 0xFFD50000)
}

data class RealTimeTrafficResult(
    val origin: LocationPoint,
    val destination: LocationPoint,
    val roadDistanceKm: Double,
    val standardDurationMinutes: Int,
    val trafficDurationMinutes: Int,
    val trafficDelayMinutes: Int,
    val trafficCondition: TrafficCondition,
    val corridorSummary: String,
    val congestionFactor: Double = 1.0,
    val isLiveFromGoogleMaps: Boolean = false,
    val polylinePoints: List<LocationPoint> = emptyList()
)

data class RealTimeFareEstimate(
    val category: VehicleCategory,
    val trafficResult: RealTimeTrafficResult,
    val baseFare: Double,
    val distanceCharge: Double,
    val timeCharge: Double,
    val trafficCongestionSurcharge: Double,
    val bookingFee: Double,
    val subtotal: Double,
    val surgeMultiplier: Double,
    val surgeAmount: Double,
    val surgeReason: String,
    val discountAmount: Double,
    val couponCode: String? = null,
    val totalFare: Double,
    val estimatedPickupEtaMinutes: Int = 4
)


