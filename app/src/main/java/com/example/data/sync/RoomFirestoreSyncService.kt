package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.core.model.*
import com.example.data.local.CachedTripDao
import com.example.data.local.CachedTripEntity
import com.example.data.local.MtaaniDatabase
import com.example.data.local.SavedPlaceDao
import com.example.data.local.SavedPlaceEntity
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Service managing real-time bidirectional synchronization between local Room Database
 * and Cloud Firestore collections (trips, drivers, users, saved_places).
 */
class RoomFirestoreSyncService(
    private val context: Context,
    private val db: MtaaniDatabase = MtaaniDatabase.getInstance(context)
) {
    private val tag = "MtaaniSyncService"
    private val scope = CoroutineScope(Dispatchers.IO)

    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    private val tripDao: CachedTripDao = db.cachedTripDao()
    private val savedPlaceDao: SavedPlaceDao = db.savedPlaceDao()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(System.currentTimeMillis())
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private var activeTripListener: ListenerRegistration? = null
    private var driverListener: ListenerRegistration? = null

    /**
     * Synchronize a Trip entity to Cloud Firestore and cache it locally in Room.
     */
    suspend fun syncTripToFirestore(trip: Trip): Boolean {
        return try {
            _isSyncing.value = true
            val tripMap = hashMapOf<String, Any?>(
                "id" to trip.id,
                "riderId" to trip.riderId,
                "riderName" to trip.riderName,
                "riderPhone" to trip.riderPhone,
                "driverId" to trip.driverId,
                "driverName" to trip.driverName,
                "driverPhone" to trip.driverPhone,
                "driverRating" to trip.driverRating,
                "driverAvatar" to trip.driverAvatar,
                "vehiclePlate" to trip.vehiclePlate,
                "vehicleMakeModel" to trip.vehicleMakeModel,
                "vehicleColor" to trip.vehicleColor,
                "categoryId" to trip.categoryId,
                "categoryName" to trip.categoryName,
                "vehicleCapacity" to trip.vehicleCapacity,
                "pickup" to mapOf(
                    "name" to trip.pickup.name,
                    "address" to trip.pickup.address,
                    "latitude" to trip.pickup.latitude,
                    "longitude" to trip.pickup.longitude,
                    "placeId" to trip.pickup.placeId
                ),
                "destination" to mapOf(
                    "name" to trip.destination.name,
                    "address" to trip.destination.address,
                    "latitude" to trip.destination.latitude,
                    "longitude" to trip.destination.longitude,
                    "placeId" to trip.destination.placeId
                ),
                "status" to trip.status.name,
                "estimatedDistanceKm" to trip.estimatedDistanceKm,
                "estimatedDurationMins" to trip.estimatedDurationMins,
                "estimatedFare" to trip.estimatedFare,
                "finalFare" to trip.finalFare,
                "paymentMethod" to trip.paymentMethod.name,
                "paymentStatus" to trip.paymentStatus.name,
                "mpesaReceiptNumber" to trip.mpesaReceiptNumber,
                "driverCurrentLat" to trip.driverCurrentLat,
                "driverCurrentLng" to trip.driverCurrentLng,
                "sosAlertActive" to trip.sosAlertActive,
                "riderRatingForDriver" to trip.riderRatingForDriver,
                "riderFeedback" to trip.riderFeedback,
                "riderCompliments" to trip.riderCompliments,
                "tipAmount" to trip.tipAmount,
                "driverRatingForRider" to trip.driverRatingForRider,
                "driverFeedbackForRider" to trip.driverFeedbackForRider,
                "driverComplimentsForRider" to trip.driverComplimentsForRider,
                "createdAt" to trip.createdAt,
                "lastUpdated" to FieldValue.serverTimestamp()
            )

            // 1. Write to Firestore
            firestore.collection("trips")
                .document(trip.id)
                .set(tripMap, SetOptions.merge())
                .await()

            // 2. Cache in Room DB
            tripDao.insertTrip(
                CachedTripEntity(
                    tripId = trip.id,
                    riderName = trip.riderName,
                    driverName = trip.driverName.ifBlank { "Unassigned" },
                    pickupAddress = trip.pickup.name,
                    destinationAddress = trip.destination.name,
                    finalFare = trip.finalFare,
                    status = trip.status.name,
                    timestamp = trip.createdAt
                )
            )

            _lastSyncTimestamp.value = System.currentTimeMillis()
            _isSyncing.value = false
            Log.d(tag, "Trip ${trip.id} synced to Firestore and cached in Room.")
            true
        } catch (e: Exception) {
            Log.w(tag, "Firestore sync fallback (Offline/Mock mode): ${e.message}")
            // Even if offline, persist to Room DB
            tripDao.insertTrip(
                CachedTripEntity(
                    tripId = trip.id,
                    riderName = trip.riderName,
                    driverName = trip.driverName.ifBlank { "Pending Driver" },
                    pickupAddress = trip.pickup.name,
                    destinationAddress = trip.destination.name,
                    finalFare = trip.finalFare,
                    status = trip.status.name,
                    timestamp = trip.createdAt
                )
            )
            _isSyncing.value = false
            false
        }
    }

    /**
     * Start real-time Firestore listener for active trip changes
     */
    fun observeActiveTrip(tripId: String, onTripUpdated: (Trip) -> Unit) {
        activeTripListener?.remove()
        try {
            activeTripListener = firestore.collection("trips")
                .document(tripId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Listen failed for trip $tripId: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val parsedTrip = parseTripFromSnapshot(snapshot)
                        if (parsedTrip != null) {
                            onTripUpdated(parsedTrip)
                            // Update Room cache asynchronously
                            scope.launch {
                                tripDao.insertTrip(
                                    CachedTripEntity(
                                        tripId = parsedTrip.id,
                                        riderName = parsedTrip.riderName,
                                        driverName = parsedTrip.driverName,
                                        pickupAddress = parsedTrip.pickup.name,
                                        destinationAddress = parsedTrip.destination.name,
                                        finalFare = parsedTrip.finalFare,
                                        status = parsedTrip.status.name,
                                        timestamp = parsedTrip.createdAt
                                    )
                                )
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            Log.w(tag, "Error setting active trip listener: ${e.message}")
        }
    }

    /**
     * Sync Driver Profile, Vehicle Details, Documents, and Real-time Geo Coordinates to Firestore
     */
    suspend fun syncDriverProfile(profile: DriverProfile): Boolean {
        return try {
            val driverMap = hashMapOf<String, Any?>(
                "driverId" to profile.driverId,
                "fullName" to profile.fullName,
                "phone" to profile.phone,
                "email" to profile.email,
                "nationalId" to profile.nationalId,
                "licenseNumber" to profile.licenseNumber,
                "vehicleMake" to profile.vehicleMake,
                "vehicleModel" to profile.vehicleModel,
                "vehicleYear" to profile.vehicleYear,
                "vehicleColor" to profile.vehicleColor,
                "registrationPlate" to profile.registrationPlate,
                "categoryId" to profile.categoryId,
                "verificationStatus" to profile.verificationStatus.name,
                "rating" to profile.rating,
                "totalTrips" to profile.totalTrips,
                "isOnline" to profile.isOnline,
                "currentLat" to profile.currentLat,
                "currentLng" to profile.currentLng,
                "heading" to profile.heading,
                "activeZone" to profile.activeZone,
                "documentsCount" to profile.documents.size,
                "lastUpdated" to FieldValue.serverTimestamp()
            )

            firestore.collection("drivers")
                .document(profile.driverId)
                .set(driverMap, SetOptions.merge())
                .await()

            Log.d(tag, "Driver profile ${profile.driverId} updated in Firestore.")
            true
        } catch (e: Exception) {
            Log.w(tag, "Could not sync driver profile to Firestore: ${e.message}")
            false
        }
    }

    /**
     * Sync User Profile (Rider) to Firestore
     */
    suspend fun syncUserProfile(profile: UserProfile): Boolean {
        return try {
            val userMap = hashMapOf<String, Any?>(
                "id" to profile.id,
                "name" to profile.name,
                "phone" to profile.phone,
                "email" to profile.email,
                "role" to profile.role.name,
                "avatarUrl" to profile.avatarUrl,
                "rating" to profile.rating,
                "ratingsCount" to profile.ratingsCount,
                "totalTrips" to profile.totalTrips,
                "referralCode" to profile.referralCode,
                "lastUpdated" to FieldValue.serverTimestamp()
            )
            firestore.collection("users")
                .document(profile.id)
                .set(userMap, SetOptions.merge())
                .await()
            Log.d(tag, "User profile ${profile.id} synced to Firestore.")
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to sync user profile: ${e.message}")
            false
        }
    }

    /**
     * Save Rider rating and feedback to Driver Profile and Trip in Firestore
     */
    suspend fun syncRiderRatingToFirestore(
        driverId: String,
        tripId: String,
        riderId: String,
        riderName: String,
        rating: Int,
        feedback: String,
        compliments: List<String>,
        tipAmount: Double,
        newAverageDriverRating: Double,
        newDriverRatingsCount: Int
    ): Boolean {
        return try {
            val reviewId = "rev_${System.currentTimeMillis()}"
            val reviewData = hashMapOf<String, Any?>(
                "id" to reviewId,
                "tripId" to tripId,
                "riderId" to riderId,
                "riderName" to riderName,
                "rating" to rating,
                "feedback" to feedback,
                "compliments" to compliments,
                "tipAmount" to tipAmount,
                "timestamp" to System.currentTimeMillis()
            )

            // 1. Add review to driver's reviews subcollection
            firestore.collection("drivers")
                .document(driverId)
                .collection("reviews")
                .document(reviewId)
                .set(reviewData)
                .await()

            // 2. Update Driver profile rating summary
            firestore.collection("drivers")
                .document(driverId)
                .set(
                    mapOf(
                        "rating" to newAverageDriverRating,
                        "ratingsCount" to newDriverRatingsCount,
                        "lastRatingTimestamp" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()

            // 3. Update Trip document with rating
            firestore.collection("trips")
                .document(tripId)
                .set(
                    mapOf(
                        "riderRatingForDriver" to rating,
                        "riderFeedback" to feedback,
                        "riderCompliments" to compliments,
                        "tipAmount" to tipAmount,
                        "ratedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()

            Log.d(tag, "Rider rating successfully saved to Firestore for driver $driverId")
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to save rider rating to Firestore: ${e.message}")
            false
        }
    }

    /**
     * Save Driver rating and feedback for Rider to User Profile and Trip in Firestore
     */
    suspend fun syncDriverRatingForRiderToFirestore(
        riderId: String,
        tripId: String,
        driverId: String,
        driverName: String,
        rating: Int,
        feedback: String,
        compliments: List<String>,
        newAverageRiderRating: Double,
        newRiderRatingsCount: Int
    ): Boolean {
        return try {
            val reviewId = "rev_rider_${System.currentTimeMillis()}"
            val reviewData = hashMapOf<String, Any?>(
                "id" to reviewId,
                "tripId" to tripId,
                "driverId" to driverId,
                "driverName" to driverName,
                "rating" to rating,
                "feedback" to feedback,
                "compliments" to compliments,
                "timestamp" to System.currentTimeMillis()
            )

            // 1. Add review to user's reviews subcollection
            firestore.collection("users")
                .document(riderId)
                .collection("reviews")
                .document(reviewId)
                .set(reviewData)
                .await()

            // 2. Update User profile rating summary
            firestore.collection("users")
                .document(riderId)
                .set(
                    mapOf(
                        "rating" to newAverageRiderRating,
                        "ratingsCount" to newRiderRatingsCount,
                        "lastRatingTimestamp" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()

            // 3. Update Trip document with driver's feedback on rider
            firestore.collection("trips")
                .document(tripId)
                .set(
                    mapOf(
                        "driverRatingForRider" to rating,
                        "driverFeedbackForRider" to feedback,
                        "driverComplimentsForRider" to compliments,
                        "driverRatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()

            Log.d(tag, "Driver rating for rider successfully saved to Firestore for user $riderId")
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to save driver rating for rider to Firestore: ${e.message}")
            false
        }
    }

    /**
     * Bidirectional sync for Saved Places between Room and Firestore
     */
    suspend fun syncSavedPlaces(userId: String) {
        try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("saved_places")
                .get()
                .await()

            for (doc in snapshot.documents) {
                val title = doc.getString("title") ?: continue
                val address = doc.getString("address") ?: ""
                val lat = doc.getDouble("latitude") ?: continue
                val lng = doc.getDouble("longitude") ?: continue
                val type = doc.getString("placeType") ?: "FAVORITE"

                savedPlaceDao.insertPlace(
                    SavedPlaceEntity(
                        title = title,
                        address = address,
                        latitude = lat,
                        longitude = lng,
                        placeType = type
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(tag, "Saved places sync exception: ${e.message}")
        }
    }

    fun stopListening() {
        activeTripListener?.remove()
        activeTripListener = null
        driverListener?.remove()
        driverListener = null
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseTripFromSnapshot(doc: DocumentSnapshot): Trip? {
        return try {
            val id = doc.id
            val riderId = doc.getString("riderId") ?: ""
            val riderName = doc.getString("riderName") ?: "Rider"
            val riderPhone = doc.getString("riderPhone") ?: ""
            val driverId = doc.getString("driverId") ?: ""
            val driverName = doc.getString("driverName") ?: ""
            val driverPhone = doc.getString("driverPhone") ?: ""
            val driverRating = doc.getDouble("driverRating") ?: 4.9
            val driverAvatar = doc.getString("driverAvatar") ?: ""
            val vehiclePlate = doc.getString("vehiclePlate") ?: ""
            val vehicleMakeModel = doc.getString("vehicleMakeModel") ?: ""
            val vehicleColor = doc.getString("vehicleColor") ?: ""
            val categoryId = doc.getString("categoryId") ?: "cat_economy"
            val categoryName = doc.getString("categoryName") ?: "Mtaani Economy"
            val vehicleCapacity = (doc.getLong("vehicleCapacity") ?: 4L).toInt()

            val pickupMap = doc.get("pickup") as? Map<String, Any> ?: emptyMap()
            val pickup = LocationPoint(
                name = pickupMap["name"] as? String ?: "Pickup",
                address = pickupMap["address"] as? String ?: "",
                latitude = (pickupMap["latitude"] as? Number)?.toDouble() ?: -1.286389,
                longitude = (pickupMap["longitude"] as? Number)?.toDouble() ?: 36.817223
            )

            val destMap = doc.get("destination") as? Map<String, Any> ?: emptyMap()
            val destination = LocationPoint(
                name = destMap["name"] as? String ?: "Destination",
                address = destMap["address"] as? String ?: "",
                latitude = (destMap["latitude"] as? Number)?.toDouble() ?: -1.265000,
                longitude = (destMap["longitude"] as? Number)?.toDouble() ?: 36.805000
            )

            val statusStr = doc.getString("status") ?: TripStatus.REQUESTED.name
            val status = try { TripStatus.valueOf(statusStr) } catch (e: Exception) { TripStatus.REQUESTED }

            val estimatedDistanceKm = doc.getDouble("estimatedDistanceKm") ?: 5.0
            val estimatedDurationMins = (doc.getLong("estimatedDurationMins") ?: 15L).toInt()
            val estimatedFare = doc.getDouble("estimatedFare") ?: 350.0
            val finalFare = doc.getDouble("finalFare") ?: estimatedFare

            val paymentMethodStr = doc.getString("paymentMethod") ?: PaymentMethod.MPESA.name
            val paymentMethod = try { PaymentMethod.valueOf(paymentMethodStr) } catch (e: Exception) { PaymentMethod.MPESA }

            val paymentStatusStr = doc.getString("paymentStatus") ?: PaymentStatus.PENDING.name
            val paymentStatus = try { PaymentStatus.valueOf(paymentStatusStr) } catch (e: Exception) { PaymentStatus.PENDING }

            val mpesaReceiptNumber = doc.getString("mpesaReceiptNumber")
            val driverCurrentLat = doc.getDouble("driverCurrentLat") ?: pickup.latitude
            val driverCurrentLng = doc.getDouble("driverCurrentLng") ?: pickup.longitude
            val riderRatingForDriver = doc.getLong("riderRatingForDriver")?.toInt()
            val riderFeedback = doc.getString("riderFeedback")
            val riderCompliments = (doc.get("riderCompliments") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val tipAmount = doc.getDouble("tipAmount") ?: 0.0
            val driverRatingForRider = doc.getLong("driverRatingForRider")?.toInt()
            val driverFeedbackForRider = doc.getString("driverFeedbackForRider")
            val driverComplimentsForRider = (doc.get("driverComplimentsForRider") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()

            Trip(
                id = id,
                riderId = riderId,
                riderName = riderName,
                riderPhone = riderPhone,
                driverId = driverId,
                driverName = driverName,
                driverPhone = driverPhone,
                driverRating = driverRating,
                driverAvatar = driverAvatar,
                vehiclePlate = vehiclePlate,
                vehicleMakeModel = vehicleMakeModel,
                vehicleColor = vehicleColor,
                categoryId = categoryId,
                categoryName = categoryName,
                vehicleCapacity = vehicleCapacity,
                pickup = pickup,
                destination = destination,
                status = status,
                estimatedDistanceKm = estimatedDistanceKm,
                estimatedDurationMins = estimatedDurationMins,
                baseFare = 150.0,
                distanceCharge = 150.0,
                timeCharge = 50.0,
                bookingFee = 30.0,
                estimatedFare = estimatedFare,
                finalFare = finalFare,
                paymentMethod = paymentMethod,
                paymentStatus = paymentStatus,
                mpesaReceiptNumber = mpesaReceiptNumber,
                riderRatingForDriver = riderRatingForDriver,
                riderFeedback = riderFeedback,
                riderCompliments = riderCompliments,
                tipAmount = tipAmount,
                driverRatingForRider = driverRatingForRider,
                driverFeedbackForRider = driverFeedbackForRider,
                driverComplimentsForRider = driverComplimentsForRider,
                driverCurrentLat = driverCurrentLat,
                driverCurrentLng = driverCurrentLng,
                createdAt = createdAt
            )
        } catch (e: Exception) {
            Log.e(tag, "Failed to parse trip document: ${e.message}")
            null
        }
    }

    /**
     * Synchronize SOS Emergency Alert to Firestore /sos_alerts collection
     */
    suspend fun syncSosAlertToFirestore(
        alertId: String,
        tripId: String?,
        userId: String,
        userName: String,
        userPhone: String,
        userRole: String,
        latitude: Double,
        longitude: Double,
        locationAddress: String,
        driverName: String?,
        vehiclePlate: String?,
        emergencyContactName: String,
        emergencyContactPhone: String,
        status: String = "ACTIVE_DISPATCHED"
    ): Boolean {
        return try {
            val alertData = hashMapOf<String, Any?>(
                "alertId" to alertId,
                "tripId" to tripId,
                "userId" to userId,
                "userName" to userName,
                "userPhone" to userPhone,
                "userRole" to userRole,
                "latitude" to latitude,
                "longitude" to longitude,
                "locationAddress" to locationAddress,
                "driverName" to driverName,
                "vehiclePlate" to vehiclePlate,
                "emergencyContactName" to emergencyContactName,
                "emergencyContactPhone" to emergencyContactPhone,
                "status" to status,
                "timestamp" to System.currentTimeMillis(),
                "serverTimestamp" to FieldValue.serverTimestamp()
            )
            firestore.collection("sos_alerts")
                .document(alertId)
                .set(alertData, SetOptions.merge())
                .await()
            Log.d(tag, "SOS Emergency alert $alertId recorded in Firestore /sos_alerts")
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to record SOS in Firestore: ${e.message}")
            false
        }
    }

    /**
     * Synchronize post-payment Tip to Firestore /driver_tips and update driver wallet
     */
    suspend fun syncDriverTipToFirestore(
        tripId: String,
        driverId: String,
        riderId: String,
        riderName: String,
        tipAmount: Double,
        tipPercentage: Int,
        mpesaReceipt: String?
    ): Boolean {
        return try {
            val tipId = "tip_${tripId}_${System.currentTimeMillis()}"
            val tipData = hashMapOf<String, Any?>(
                "tipId" to tipId,
                "tripId" to tripId,
                "driverId" to driverId,
                "riderId" to riderId,
                "riderName" to riderName,
                "tipAmount" to tipAmount,
                "tipPercentage" to tipPercentage,
                "mpesaReceipt" to mpesaReceipt,
                "timestamp" to System.currentTimeMillis(),
                "serverTimestamp" to FieldValue.serverTimestamp()
            )
            firestore.collection("driver_tips").document(tipId).set(tipData, SetOptions.merge()).await()
            // Increment driver total earnings in Firestore
            firestore.collection("drivers").document(driverId)
                .update(
                    mapOf(
                        "walletBalance" to FieldValue.increment(tipAmount),
                        "totalEarnings" to FieldValue.increment(tipAmount),
                        "todayEarnings" to FieldValue.increment(tipAmount)
                    )
                ).await()
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to sync tip to Firestore: ${e.message}")
            false
        }
    }

    /**
     * Real-time Chat message synchronization between Rider and Driver in Firestore
     * Collection path: /trips/{tripId}/messages
     */
    fun listenToTripChat(
        tripId: String,
        onMessagesUpdated: (List<ChatMessage>) -> Unit
    ): ListenerRegistration? {
        return try {
            firestore.collection("trips")
                .document(tripId)
                .collection("messages")
                .orderBy("timestamp")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Trip chat listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val messages = snapshot.documents.mapNotNull { doc ->
                            try {
                                val id = doc.getString("id") ?: doc.id
                                val msgTripId = doc.getString("tripId") ?: tripId
                                val senderId = doc.getString("senderId") ?: ""
                                val senderName = doc.getString("senderName") ?: "User"
                                val senderRoleStr = doc.getString("senderRole") ?: "RIDER"
                                val senderRole = try { UserRole.valueOf(senderRoleStr) } catch (e: Exception) { UserRole.RIDER }
                                val text = doc.getString("text") ?: ""
                                val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                                val isRead = doc.getBoolean("isRead") ?: false
                                val isQuickPreset = doc.getBoolean("isQuickPreset") ?: false

                                ChatMessage(
                                    id = id,
                                    tripId = msgTripId,
                                    senderId = senderId,
                                    senderName = senderName,
                                    senderRole = senderRole,
                                    text = text,
                                    timestamp = timestamp,
                                    isRead = isRead,
                                    isQuickPreset = isQuickPreset
                                )
                            } catch (e: Exception) {
                                null
                            }
                        }
                        onMessagesUpdated(messages)
                    }
                }
        } catch (e: Exception) {
            Log.w(tag, "Failed to register trip chat listener: ${e.message}")
            null
        }
    }

    /**
     * Send a real-time chat message to Firestore
     */
    suspend fun sendChatMessage(message: ChatMessage): Boolean {
        return try {
            val msgData = hashMapOf<String, Any?>(
                "id" to message.id,
                "tripId" to message.tripId,
                "senderId" to message.senderId,
                "senderName" to message.senderName,
                "senderRole" to message.senderRole.name,
                "text" to message.text,
                "timestamp" to message.timestamp,
                "serverTimestamp" to FieldValue.serverTimestamp(),
                "isRead" to message.isRead,
                "isQuickPreset" to message.isQuickPreset
            )
            firestore.collection("trips")
                .document(message.tripId)
                .collection("messages")
                .document(message.id)
                .set(msgData)
                .await()
            Log.d(tag, "Chat message sent for trip ${message.tripId}")
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to send chat message: ${e.message}")
            false
        }
    }

    /**
     * Save a scheduled future ride request to Cloud Firestore
     * Collection: /scheduled_rides
     */
    suspend fun saveScheduledRideToFirestore(ride: ScheduledRide): Boolean {
        return try {
            val rideData = hashMapOf<String, Any?>(
                "id" to ride.id,
                "riderId" to ride.riderId,
                "riderName" to ride.riderName,
                "riderPhone" to ride.riderPhone,
                "pickup" to mapOf(
                    "name" to ride.pickup.name,
                    "address" to ride.pickup.address,
                    "latitude" to ride.pickup.latitude,
                    "longitude" to ride.pickup.longitude,
                    "placeId" to ride.pickup.placeId
                ),
                "destination" to mapOf(
                    "name" to ride.destination.name,
                    "address" to ride.destination.address,
                    "latitude" to ride.destination.latitude,
                    "longitude" to ride.destination.longitude,
                    "placeId" to ride.destination.placeId
                ),
                "scheduledEpochMillis" to ride.scheduledEpochMillis,
                "scheduledDateTimeText" to ride.scheduledDateTimeText,
                "categoryId" to ride.categoryId,
                "categoryName" to ride.categoryName,
                "estimatedFare" to ride.estimatedFare,
                "estimatedDistanceKm" to ride.estimatedDistanceKm,
                "estimatedDurationMins" to ride.estimatedDurationMins,
                "paymentMethod" to ride.paymentMethod.name,
                "status" to ride.status.name,
                "driverId" to ride.driverId,
                "driverName" to ride.driverName,
                "specialNotes" to ride.specialNotes,
                "createdAt" to ride.createdAt,
                "serverTimestamp" to FieldValue.serverTimestamp()
            )
            firestore.collection("scheduled_rides")
                .document(ride.id)
                .set(rideData, SetOptions.merge())
                .await()
            Log.d(tag, "Scheduled ride ${ride.id} saved to Firestore /scheduled_rides")
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to save scheduled ride to Firestore: ${e.message}")
            false
        }
    }

    /**
     * Real-time listener for user scheduled rides in Firestore
     */
    fun listenToScheduledRides(
        riderId: String,
        onRidesUpdated: (List<ScheduledRide>) -> Unit
    ): ListenerRegistration? {
        return try {
            firestore.collection("scheduled_rides")
                .whereEqualTo("riderId", riderId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(tag, "Scheduled rides listener error: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val rides = snapshot.documents.mapNotNull { doc ->
                            try {
                                parseScheduledRideDocument(doc)
                            } catch (e: Exception) {
                                null
                            }
                        }
                        onRidesUpdated(rides)
                    }
                }
        } catch (e: Exception) {
            Log.w(tag, "Failed to register scheduled rides listener: ${e.message}")
            null
        }
    }

    /**
     * Cancel a scheduled ride in Firestore
     */
    suspend fun cancelScheduledRideInFirestore(rideId: String): Boolean {
        return try {
            firestore.collection("scheduled_rides")
                .document(rideId)
                .update("status", ScheduledRideStatus.CANCELLED.name)
                .await()
            true
        } catch (e: Exception) {
            Log.w(tag, "Failed to cancel scheduled ride in Firestore: ${e.message}")
            false
        }
    }

    private fun parseScheduledRideDocument(doc: DocumentSnapshot): ScheduledRide? {
        return try {
            val id = doc.getString("id") ?: doc.id
            val riderId = doc.getString("riderId") ?: ""
            val riderName = doc.getString("riderName") ?: ""
            val riderPhone = doc.getString("riderPhone") ?: ""
            val pickupMap = doc.get("pickup") as? Map<*, *> ?: emptyMap<String, Any>()
            val pickup = LocationPoint(
                name = pickupMap["name"] as? String ?: "Pickup",
                address = pickupMap["address"] as? String ?: "",
                latitude = (pickupMap["latitude"] as? Number)?.toDouble() ?: -1.286389,
                longitude = (pickupMap["longitude"] as? Number)?.toDouble() ?: 36.817223,
                placeId = pickupMap["placeId"] as? String ?: "pickup"
            )
            val destMap = doc.get("destination") as? Map<*, *> ?: emptyMap<String, Any>()
            val destination = LocationPoint(
                name = destMap["name"] as? String ?: "Destination",
                address = destMap["address"] as? String ?: "",
                latitude = (destMap["latitude"] as? Number)?.toDouble() ?: -1.3197,
                longitude = (destMap["longitude"] as? Number)?.toDouble() ?: 36.8250,
                placeId = destMap["placeId"] as? String ?: "dest"
            )
            val scheduledEpochMillis = doc.getLong("scheduledEpochMillis") ?: System.currentTimeMillis()
            val scheduledDateTimeText = doc.getString("scheduledDateTimeText") ?: "Upcoming"
            val categoryId = doc.getString("categoryId") ?: "cat_economy"
            val categoryName = doc.getString("categoryName") ?: "Mtaani Eco"
            val estimatedFare = (doc.get("estimatedFare") as? Number)?.toDouble() ?: 450.0
            val estimatedDistanceKm = (doc.get("estimatedDistanceKm") as? Number)?.toDouble() ?: 8.5
            val estimatedDurationMins = (doc.get("estimatedDurationMins") as? Number)?.toInt() ?: 20
            val statusStr = doc.getString("status") ?: ScheduledRideStatus.SCHEDULED.name
            val status = try { ScheduledRideStatus.valueOf(statusStr) } catch (e: Exception) { ScheduledRideStatus.SCHEDULED }
            val paymentMethodStr = doc.getString("paymentMethod") ?: PaymentMethod.MPESA.name
            val paymentMethod = try { PaymentMethod.valueOf(paymentMethodStr) } catch (e: Exception) { PaymentMethod.MPESA }
            val driverId = doc.getString("driverId")
            val driverName = doc.getString("driverName")
            val specialNotes = doc.getString("specialNotes")
            val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()

            ScheduledRide(
                id = id,
                riderId = riderId,
                riderName = riderName,
                riderPhone = riderPhone,
                pickup = pickup,
                destination = destination,
                scheduledEpochMillis = scheduledEpochMillis,
                scheduledDateTimeText = scheduledDateTimeText,
                categoryId = categoryId,
                categoryName = categoryName,
                estimatedFare = estimatedFare,
                estimatedDistanceKm = estimatedDistanceKm,
                estimatedDurationMins = estimatedDurationMins,
                paymentMethod = paymentMethod,
                status = status,
                driverId = driverId,
                driverName = driverName,
                specialNotes = specialNotes,
                createdAt = createdAt
            )
        } catch (e: Exception) {
            null
        }
    }
}

