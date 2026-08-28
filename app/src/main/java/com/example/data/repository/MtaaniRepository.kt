package com.example.data.repository

import android.content.Context
import com.example.core.model.*
import com.example.core.network.NetworkConnectivityObserver
import com.example.data.auth.FirebaseAuthManager
import com.example.data.local.MtaaniDatabase
import com.example.data.local.RecentSearchEntity
import com.example.data.local.SavedPlaceEntity
import com.example.data.notification.MtaaniNotificationService
import com.example.data.payment.MpesaPaymentService
import com.example.data.payment.MpesaPaymentState
import com.example.data.service.DemandHeatMapService
import com.example.data.service.GoogleMapsDirectionsService
import com.example.data.service.RealTimeFareService
import com.example.data.sync.RoomFirestoreSyncService
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

class MtaaniRepository(private val context: Context) {

    private val db = MtaaniDatabase.getInstance(context)
    private val scope = CoroutineScope(Dispatchers.IO)

    // Room-to-Firestore Realtime Synchronization Service
    val syncService = RoomFirestoreSyncService(context, db)

    // Safaricom M-Pesa Daraja Payment Module
    val mpesaService = MpesaPaymentService()

    // Google Maps Directions & Nairobi Realtime Traffic Service
    val directionsService = GoogleMapsDirectionsService(context)

    // Nairobi Demand Heatmap & Historical Request Analytics Service
    val demandHeatMapService = DemandHeatMapService(context, db.historicalDemandDao())

    // Real-Time Fare Estimate Service
    val realTimeFareService = RealTimeFareService(directionsService, demandHeatMapService)

    // Expose Heatmap flows
    val demandZones: StateFlow<List<DemandZone>> = demandHeatMapService.demandZones
    val selectedHeatmapFilter: StateFlow<HeatmapTimeFilter> = demandHeatMapService.selectedFilter
    val isHeatmapVisible: StateFlow<Boolean> = demandHeatMapService.isHeatmapVisible

    fun setHeatmapFilter(filter: HeatmapTimeFilter) {
        demandHeatMapService.setTimeFilter(filter)
    }

    fun toggleHeatmapVisibility() {
        demandHeatMapService.toggleHeatmapVisibility()
    }

    fun setHeatmapVisibility(visible: Boolean) {
        demandHeatMapService.setHeatmapVisibility(visible)
    }

    suspend fun getTrafficRoute(origin: LocationPoint, destination: LocationPoint): RealTimeTrafficResult {
        return directionsService.getRealTimeTrafficRoute(origin, destination)
    }

    suspend fun calculateRealTimeFare(
        category: VehicleCategory,
        pickup: LocationPoint,
        destination: LocationPoint,
        promotion: Promotion? = null
    ): RealTimeFareEstimate {
        return realTimeFareService.calculateRealTimeFare(category, pickup, destination, promotion)
    }

    // Firebase Auth Manager
    val authManager = FirebaseAuthManager(context)
    val authState: StateFlow<AuthState> = authManager.authState

    // Global Loading State for asynchronous operations (fares, booking, auth, payments)
    private val _loadingState = MutableStateFlow(LoadingState(isVisible = false))
    val loadingState: StateFlow<LoadingState> = _loadingState.asStateFlow()

    // Current authenticated user
    private val _currentUser = MutableStateFlow(
        UserProfile(
            id = "usr_gab_001",
            name = "Gabriel Kanjiri",
            phone = "+254 712 345 678",
            email = "gabkanjiri@gmail.com",
            role = UserRole.RIDER,
            avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
            rating = 4.95,
            totalTrips = 38,
            referralCode = "MTAANI-GAB"
        )
    )
    val currentUser: StateFlow<UserProfile> = _currentUser.asStateFlow()

    // Current driver profile (for driver mode)
    private val _driverProfile = MutableStateFlow(
        DriverProfile(
            driverId = "drv_john_007",
            fullName = "John Mwangi Kamau",
            phone = "+254 722 890 123",
            email = "john.kamau@mtaaniride.co.ke",
            nationalId = "31984210",
            licenseNumber = "DL-2021-9876",
            vehicleMake = "Toyota",
            vehicleModel = "Fielder Hybrid",
            vehicleYear = 2020,
            vehicleColor = "Silver Metallic",
            registrationPlate = "KDF 742W",
            categoryId = "cat_economy",
            verificationStatus = DriverVerificationStatus.APPROVED,
            documents = listOf(
                DriverDocument("doc_1", DocumentType.NATIONAL_ID, "National ID Card", "31984210", "N/A", DocumentStatus.APPROVED),
                DriverDocument("doc_2", DocumentType.DRIVING_LICENSE, "Valid Driving License (Class B)", "DL-9876", "14 Dec 2027", DocumentStatus.APPROVED),
                DriverDocument("doc_3", DocumentType.VEHICLE_INSURANCE, "PSV Comprehensive Insurance", "INS-4421-2026", "20 Nov 2026", DocumentStatus.APPROVED),
                DriverDocument("doc_4", DocumentType.VEHICLE_INSPECTION, "NTSA Vehicle Inspection Certificate", "NTSA-8921", "15 Jun 2027", DocumentStatus.APPROVED)
            ),
            mpesaPayoutNumber = "+254 722 890 123",
            rating = 4.92,
            totalTrips = 340,
            acceptanceRate = 96,
            cancellationRate = 1,
            todayEarnings = 4850.0,
            totalEarnings = 142600.0,
            walletBalance = 9200.0,
            isOnline = true,
            currentLat = -1.265000,
            currentLng = 36.805000
        )
    )
    val driverProfile: StateFlow<DriverProfile> = _driverProfile.asStateFlow()

    // Vehicle categories
    private val _vehicleCategories = MutableStateFlow(
        listOf(
            VehicleCategory("cat_economy", "Mtaani Economy", "Affordable & fast everyday rides (Vitz, Demio, Alto)", 4, 150.0, 35.0, 4.0, 30.0, 200.0, 1.0, 3, "🚗"),
            VehicleCategory("cat_comfort", "Mtaani Comfort", "Air-conditioned spacious sedans (Axio, Premio, Note)", 4, 220.0, 48.0, 6.0, 40.0, 300.0, 1.0, 5, "✨"),
            VehicleCategory("cat_premium", "Mtaani Executive", "High-end luxury vehicles (Prado, Mercedes, CX-5)", 4, 450.0, 85.0, 12.0, 80.0, 650.0, 1.0, 7, "👑"),
            VehicleCategory("cat_xl", "Mtaani XL (6-Seater)", "Spacious family & group vans (Noah, Voxy, Alphard)", 6, 350.0, 65.0, 8.0, 50.0, 500.0, 1.0, 6, "🚐"),
            VehicleCategory("cat_boda", "Mtaani Boda Express", "Quick traffic-beating motorbike transport", 1, 80.0, 25.0, 2.5, 15.0, 100.0, 1.0, 2, "🛵")
        )
    )
    val vehicleCategories: StateFlow<List<VehicleCategory>> = _vehicleCategories.asStateFlow()

    // Active trip (Rider / Driver shared state)
    private val _activeTrip = MutableStateFlow<Trip?>(null)
    val activeTrip: StateFlow<Trip?> = _activeTrip.asStateFlow()

    // Incoming ride request for Driver
    private val _incomingDriverOffer = MutableStateFlow<Trip?>(null)
    val incomingDriverOffer: StateFlow<Trip?> = _incomingDriverOffer.asStateFlow()

    // Active Promotions
    private val _promotions = MutableStateFlow(
        listOf(
            Promotion("MTAANI50", "50% Off Flash Ride", "Get 50% off your next ride in Nairobi up to KES 250", discountPercent = 50, maxDiscount = 250.0, minFare = 200.0),
            Promotion("KARIBU2026", "Karibu Mtaani Welcome", "Enjoy 20% discount on any Comfort or Executive ride", discountPercent = 20, maxDiscount = 400.0, minFare = 300.0),
            Promotion("NAIROBIFREE", "KES 200 Off First Ride", "Flat KES 200 discount for new riders", fixedDiscount = 200.0, maxDiscount = 200.0, minFare = 250.0)
        )
    )
    val promotions: StateFlow<List<Promotion>> = _promotions.asStateFlow()

    // Service Zones
    private val _serviceZones = MutableStateFlow(
        listOf(
            ServiceZone("zn_cbd", "Nairobi CBD & Upper Hill", "Nairobi", activeDriversCount = 28, demandMultiplier = 1.0),
            ServiceZone("zn_west", "Westlands & Parklands", "Nairobi", activeDriversCount = 34, demandMultiplier = 1.1),
            ServiceZone("zn_klm", "Kilimani, Lavington & Karen", "Nairobi", activeDriversCount = 22, demandMultiplier = 1.0),
            ServiceZone("zn_jkia", "Embakasi & JKIA Airport", "Nairobi", activeDriversCount = 18, demandMultiplier = 1.2),
            ServiceZone("zn_thk", "Kasarani & Thika Corridor", "Nairobi", activeDriversCount = 15, demandMultiplier = 1.0)
        )
    )
    val serviceZones: StateFlow<List<ServiceZone>> = _serviceZones.asStateFlow()

    // All Platform Trips (for Admin and History)
    private val _allTrips = MutableStateFlow<List<Trip>>(
        listOf(
            Trip(
                id = "TRIP-89421",
                riderId = "usr_gab_001",
                riderName = "Gabriel Kanjiri",
                riderPhone = "+254 712 345 678",
                driverId = "drv_john_007",
                driverName = "John Mwangi Kamau",
                driverPhone = "+254 722 890 123",
                driverRating = 4.92,
                vehiclePlate = "KDF 742W",
                vehicleMakeModel = "Toyota Fielder",
                vehicleColor = "Silver",
                categoryId = "cat_comfort",
                categoryName = "Mtaani Comfort",
                pickup = LocationPoint("Westlands (Sarit Centre)", "Mpaka Rd, Westlands", -1.261899, 36.804565),
                destination = LocationPoint("Nairobi CBD (Kencom)", "Kenyatta Ave, Nairobi", -1.286389, 36.817223),
                status = TripStatus.PAYMENT_COMPLETED,
                estimatedDistanceKm = 4.8,
                estimatedDurationMins = 16,
                baseFare = 220.0,
                distanceCharge = 230.4,
                timeCharge = 96.0,
                bookingFee = 40.0,
                surgeMultiplier = 1.0,
                discountAmount = 0.0,
                estimatedFare = 580.0,
                finalFare = 580.0,
                paymentMethod = PaymentMethod.MPESA,
                paymentStatus = PaymentStatus.SUCCESS,
                mpesaReceiptNumber = "QHK812KJ94",
                riderRatingForDriver = 5,
                riderFeedback = "Great smooth ride, very punctual!",
                createdAt = System.currentTimeMillis() - 86400000L,
                completedAt = System.currentTimeMillis() - 84600000L
            ),
            Trip(
                id = "TRIP-87319",
                riderId = "usr_gab_001",
                riderName = "Gabriel Kanjiri",
                riderPhone = "+254 712 345 678",
                driverId = "drv_peter_002",
                driverName = "Peter Otieno",
                driverPhone = "+254 733 112 334",
                driverRating = 4.85,
                vehiclePlate = "KDD 318P",
                vehicleMakeModel = "Mazda Demio",
                vehicleColor = "Blue Metallic",
                categoryId = "cat_economy",
                categoryName = "Mtaani Economy",
                pickup = LocationPoint("Kilimani (Yaya Centre)", "Argwings Kodhek Rd", -1.293444, 36.786523),
                destination = LocationPoint("JKIA Airport (Terminal 1A)", "Airport North Rd", -1.321852, 36.926211),
                status = TripStatus.PAYMENT_COMPLETED,
                estimatedDistanceKm = 17.5,
                estimatedDurationMins = 35,
                baseFare = 150.0,
                distanceCharge = 612.5,
                timeCharge = 140.0,
                bookingFee = 30.0,
                surgeMultiplier = 1.0,
                discountAmount = 50.0,
                couponCode = "MTAANI50",
                estimatedFare = 880.0,
                finalFare = 880.0,
                paymentMethod = PaymentMethod.MPESA,
                paymentStatus = PaymentStatus.SUCCESS,
                mpesaReceiptNumber = "QHK491LA77",
                riderRatingForDriver = 5,
                createdAt = System.currentTimeMillis() - 172800000L,
                completedAt = System.currentTimeMillis() - 170000000L
            )
        )
    )
    val allTrips: StateFlow<List<Trip>> = _allTrips.asStateFlow()

    // Drivers list for Admin management
    private val _allDrivers = MutableStateFlow<List<DriverProfile>>(
        listOf(
            _driverProfile.value,
            DriverProfile(
                driverId = "drv_peter_002",
                fullName = "Peter Otieno Owino",
                phone = "+254 733 112 334",
                email = "peter.otieno@gmail.com",
                nationalId = "28475912",
                licenseNumber = "DL-2019-4411",
                vehicleMake = "Mazda",
                vehicleModel = "Demio Skyactiv",
                vehicleYear = 2018,
                vehicleColor = "Navy Blue",
                registrationPlate = "KDD 318P",
                categoryId = "cat_economy",
                verificationStatus = DriverVerificationStatus.APPROVED,
                rating = 4.85,
                totalTrips = 210,
                todayEarnings = 2900.0,
                totalEarnings = 98400.0,
                walletBalance = 4100.0,
                isOnline = true,
                currentLat = -1.293444,
                currentLng = 36.786523
            ),
            DriverProfile(
                driverId = "drv_sarah_003",
                fullName = "Sarah Wanjiku Njuguna",
                phone = "+254 701 445 566",
                email = "sarah.wanjiku@yahoo.com",
                nationalId = "33918274",
                licenseNumber = "DL-2022-7712",
                vehicleMake = "Nissan",
                vehicleModel = "Note e-Power",
                vehicleYear = 2021,
                vehicleColor = "Pearl White",
                registrationPlate = "KDG 109L",
                categoryId = "cat_comfort",
                verificationStatus = DriverVerificationStatus.UNDER_REVIEW,
                documents = listOf(
                    DriverDocument("doc_s1", DocumentType.NATIONAL_ID, "National ID", "33918274", "N/A", DocumentStatus.APPROVED),
                    DriverDocument("doc_s2", DocumentType.DRIVING_LICENSE, "Driving License", "DL-7712", "10 Aug 2028", DocumentStatus.PENDING),
                    DriverDocument("doc_s3", DocumentType.VEHICLE_INSURANCE, "PSV Insurance", "INS-8812", "12 Dec 2026", DocumentStatus.PENDING)
                ),
                rating = 5.0,
                totalTrips = 12,
                todayEarnings = 0.0,
                totalEarnings = 4200.0,
                walletBalance = 1200.0,
                isOnline = false,
                currentLat = -1.278444,
                currentLng = 36.852523
            )
        )
    )
    val allDrivers: StateFlow<List<DriverProfile>> = _allDrivers.asStateFlow()

    // Support Tickets
    private val _supportTickets = MutableStateFlow<List<SupportTicket>>(
        listOf(
            SupportTicket(
                id = "TKT-1042",
                userId = "usr_gab_001",
                userName = "Gabriel Kanjiri",
                userRole = UserRole.RIDER,
                tripId = "TRIP-89421",
                category = "Lost Item",
                subject = "Left umbrella in the backseat",
                message = "I think I left a black folding umbrella in the backseat of the silver Toyota Fielder.",
                status = TicketStatus.IN_PROGRESS,
                agentNotes = "Contacted driver John Mwangi. Driver confirmed item is safe and will return tomorrow."
            )
        )
    )
    val supportTickets: StateFlow<List<SupportTicket>> = _supportTickets.asStateFlow()

    // Wallet Transactions
    private val _walletTransactions = MutableStateFlow<List<WalletTransaction>>(
        listOf(
            WalletTransaction("tx_01", "Trip Fare Payment - Kencom to Sarit", 580.0, TransactionType.TRIP_PAYMENT, false, System.currentTimeMillis() - 84600000L, "TRIP-89421"),
            WalletTransaction("tx_02", "M-Pesa Topup via Daraja STK", 2000.0, TransactionType.WALLET_TOPUP, true, System.currentTimeMillis() - 170000000L, "QHK77129A"),
            WalletTransaction("tx_03", "Trip Fare Payment - Yaya to JKIA", 880.0, TransactionType.TRIP_PAYMENT, false, System.currentTimeMillis() - 170000000L, "TRIP-87319")
        )
    )
    val walletTransactions: StateFlow<List<WalletTransaction>> = _walletTransactions.asStateFlow()

    // Audit Logs
    private val _auditLogs = MutableStateFlow<List<AuditLog>>(
        listOf(
            AuditLog("aud_1", "adm_super", "Super Admin", "APPROVED_DRIVER", "drv_john_007", "Approved vehicle inspection and documents"),
            AuditLog("aud_2", "adm_ops", "Ops Dispatcher", "UPDATED_PRICING", "cat_economy", "Adjusted base fare to KES 150.00"),
            AuditLog("aud_3", "adm_fin", "Finance Admin", "VERIFIED_PAYOUT", "drv_john_007", "Processed M-Pesa B2C withdrawal KES 4,500")
        )
    )
    val auditLogs: StateFlow<List<AuditLog>> = _auditLogs.asStateFlow()

    // Global Network Observer for online/offline detection
    val networkObserver = NetworkConnectivityObserver(context)
    val isOnline: StateFlow<Boolean> = networkObserver.isOnline
    val connectionState: StateFlow<NetworkConnectionState> = networkObserver.connectionState
    val networkConnectionState: StateFlow<NetworkConnectionState> get() = connectionState

    // Real-time Chat Messages for active trip
    private val _activeChatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val activeChatMessages: StateFlow<List<ChatMessage>> = _activeChatMessages.asStateFlow()
    private var chatListener: ListenerRegistration? = null

    // Scheduled Rides for Future Bookings
    private val _scheduledRides = MutableStateFlow<List<ScheduledRide>>(
        listOf(
            ScheduledRide(
                id = "sch_jkia_01",
                riderId = "usr_gab_001",
                riderName = "Gabriel Kanjiri",
                riderPhone = "+254 712 345 678",
                pickup = LocationPoint("Kilimani Residence", "Argwings Kodhek Rd", -1.293444, 36.786523),
                destination = LocationPoint("JKIA Terminal 1A", "Airport North Rd, Embakasi", -1.3197, 36.8250),
                scheduledEpochMillis = System.currentTimeMillis() + 86400000L, // Tomorrow
                scheduledDateTimeText = "Tomorrow at 06:30 AM",
                categoryId = "cat_comfort",
                categoryName = "Mtaani Comfort",
                estimatedFare = 1450.0,
                estimatedDistanceKm = 18.2,
                estimatedDurationMins = 32,
                paymentMethod = PaymentMethod.MPESA,
                status = ScheduledRideStatus.SCHEDULED,
                specialNotes = "Early airport flight, please bring trunk space for 2 suitcases."
            )
        )
    )
    val scheduledRides: StateFlow<List<ScheduledRide>> = _scheduledRides.asStateFlow()
    private var scheduledRidesListener: ListenerRegistration? = null

    // Driver Weekly Performance & Visual Earnings Summary (recharts-style metrics)
    private val _driverWeeklySummary = MutableStateFlow<DriverWeeklySummary>(createDefaultWeeklySummary())
    val driverWeeklySummary: StateFlow<DriverWeeklySummary> = _driverWeeklySummary.asStateFlow()

    // Active lifecycle animation job
    private var tripSimulationJob: Job? = null

    // Room DB Observables
    val savedPlaces = db.savedPlaceDao().getAllSavedPlaces()
    val recentSearches = db.recentSearchDao().getRecentSearches()

    init {
        // Pre-populate default saved places if empty
        scope.launch {
            db.savedPlaceDao().insertPlace(SavedPlaceEntity(title = "Home", address = "Kilimani, Argwings Kodhek Rd, Nairobi", latitude = -1.293444, longitude = 36.786523, placeType = "HOME"))
            db.savedPlaceDao().insertPlace(SavedPlaceEntity(title = "Work", address = "Britam Tower, Hospital Rd, Upper Hill", latitude = -1.297444, longitude = 36.818523, placeType = "WORK"))
            db.savedPlaceDao().insertPlace(SavedPlaceEntity(title = "Gym", address = "Sarit Centre, Mpaka Rd, Westlands", latitude = -1.261899, longitude = 36.804565, placeType = "GYM"))
        }

        // Listen for user scheduled rides in Firestore
        scope.launch {
            syncService.listenToScheduledRides(_currentUser.value.id) { firestoreRides ->
                if (firestoreRides.isNotEmpty()) {
                    _scheduledRides.value = firestoreRides
                }
            }
        }
    }

    // GLOBAL LOADING OVERLAY CONTROLS
    fun showLoading(title: String, message: String = "", cancelable: Boolean = false) {
        _loadingState.value = LoadingState(
            isVisible = true,
            title = title,
            message = message,
            cancelable = cancelable
        )
    }

    fun hideLoading() {
        _loadingState.value = LoadingState(isVisible = false)
    }

    suspend fun <T> withLoading(
        title: String,
        message: String = "",
        delayBeforeActionMs: Long = 0L,
        cancelable: Boolean = false,
        action: suspend () -> T
    ): T {
        showLoading(title, message, cancelable)
        try {
            if (delayBeforeActionMs > 0) delay(delayBeforeActionMs)
            return action()
        } finally {
            hideLoading()
        }
    }

    // AUTH & ROLE METHODS (Firebase Auth integration)
    suspend fun signIn(email: String, pass: String, role: UserRole): Result<AuthState.Authenticated> {
        return withLoading(
            title = "Signing in to MtaaniRide...",
            message = "Authenticating credentials via Firebase...",
            delayBeforeActionMs = 600
        ) {
            val result = authManager.signInWithEmail(email, pass, role)
            result.onSuccess { auth ->
                if (role == UserRole.RIDER) {
                    _currentUser.update {
                        it.copy(
                            id = auth.userId,
                            email = auth.email,
                            name = auth.displayName,
                            role = UserRole.RIDER
                        )
                    }
                } else if (role == UserRole.DRIVER) {
                    _driverProfile.update {
                        it.copy(
                            driverId = auth.userId,
                            email = auth.email,
                            fullName = auth.displayName
                        )
                    }
                    _currentUser.update { it.copy(role = UserRole.DRIVER) }
                } else {
                    _currentUser.update { it.copy(role = UserRole.ADMIN) }
                }
            }
            result
        }
    }

    suspend fun signUp(
        name: String,
        phone: String,
        email: String,
        pass: String,
        role: UserRole
    ): Result<AuthState.Authenticated> {
        return withLoading(
            title = "Creating your Mtaani account...",
            message = "Provisioning Firebase user profile...",
            delayBeforeActionMs = 800
        ) {
            val result = authManager.signUpWithEmail(name, phone, email, pass, role)
            result.onSuccess { auth ->
                if (role == UserRole.RIDER) {
                    _currentUser.update {
                        it.copy(
                            id = auth.userId,
                            email = auth.email,
                            name = name,
                            phone = phone,
                            role = UserRole.RIDER
                        )
                    }
                } else if (role == UserRole.DRIVER) {
                    _driverProfile.update {
                        it.copy(
                            driverId = auth.userId,
                            email = auth.email,
                            fullName = name,
                            phone = phone
                        )
                    }
                    _currentUser.update { it.copy(role = UserRole.DRIVER) }
                }
            }
            result
        }
    }

    suspend fun signInWithGoogle(role: UserRole): Result<AuthState.Authenticated> {
        return withContext(Dispatchers.IO) {
            val result = authManager.signInWithGoogle(role)
            result.onSuccess { auth ->
                if (role == UserRole.RIDER) {
                    _currentUser.update {
                        it.copy(
                            id = auth.userId,
                            email = auth.email,
                            name = auth.displayName,
                            role = UserRole.RIDER
                        )
                    }
                } else if (role == UserRole.DRIVER) {
                    _driverProfile.update {
                        it.copy(
                            driverId = auth.userId,
                            email = auth.email,
                            fullName = auth.displayName
                        )
                    }
                    _currentUser.update { it.copy(role = UserRole.DRIVER) }
                } else {
                    _currentUser.update { it.copy(role = UserRole.ADMIN) }
                }
            }
            result
        }
    }

    fun signInDemo(role: UserRole) {
        val auth = authManager.signInDemo(role)
        if (role == UserRole.RIDER) {
            _currentUser.update {
                it.copy(
                    id = auth.userId,
                    email = auth.email,
                    name = auth.displayName,
                    role = UserRole.RIDER
                )
            }
        } else if (role == UserRole.DRIVER) {
            _currentUser.update { it.copy(role = UserRole.DRIVER) }
        } else {
            _currentUser.update { it.copy(role = UserRole.ADMIN) }
        }
    }

    fun signOut() {
        authManager.signOut()
    }

    fun switchRole(newRole: UserRole) {
        _currentUser.update { it.copy(role = newRole) }
    }

    fun updateUserProfile(name: String, phone: String, email: String, emergencyContactName: String, emergencyContactPhone: String) {
        _currentUser.update {
            it.copy(
                name = name,
                phone = phone,
                email = email,
                emergencyContactName = emergencyContactName,
                emergencyContactPhone = emergencyContactPhone
            )
        }
    }

    // SAVED PLACES & RECENT SEARCHES
    fun addSavedPlace(title: String, address: String, lat: Double, lng: Double, type: String) {
        scope.launch {
            db.savedPlaceDao().insertPlace(
                SavedPlaceEntity(title = title, address = address, latitude = lat, longitude = lng, placeType = type)
            )
        }
    }

    fun deleteSavedPlace(id: Long) {
        scope.launch {
            db.savedPlaceDao().deletePlaceById(id)
        }
    }

    fun recordSearch(point: LocationPoint) {
        scope.launch {
            db.recentSearchDao().insertSearch(
                RecentSearchEntity(name = point.name, address = point.address, latitude = point.latitude, longitude = point.longitude)
            )
        }
    }

    // TRIP BOOKING & DISPATCH FLOW (AUTHORITATIVE ENGINE)
    fun requestRide(
        pickup: LocationPoint,
        destination: LocationPoint,
        category: VehicleCategory,
        paymentMethod: PaymentMethod,
        appliedCoupon: Promotion? = null,
        realTimeEstimate: RealTimeFareEstimate? = null
    ): Trip {
        val distance = realTimeEstimate?.trafficResult?.roadDistanceKm
            ?: NairobiGeospatialEngine.calculateRoadDistanceKm(pickup, destination)
        val duration = realTimeEstimate?.trafficResult?.trafficDurationMinutes
            ?: NairobiGeospatialEngine.calculateDurationMinutes(distance)
        val fareResult = FareEngine.calculateFare(category, distance, duration, category.surgeMultiplier, appliedCoupon)

        val baseFare = realTimeEstimate?.baseFare ?: fareResult.baseFare
        val distanceCharge = realTimeEstimate?.distanceCharge ?: fareResult.distanceCharge
        val timeCharge = realTimeEstimate?.timeCharge ?: fareResult.timeCharge
        val bookingFee = realTimeEstimate?.bookingFee ?: fareResult.bookingFee
        val surgeMultiplier = realTimeEstimate?.surgeMultiplier ?: fareResult.surgeMultiplier
        val discountAmount = realTimeEstimate?.discountAmount ?: fareResult.discountAmount
        val totalFare = realTimeEstimate?.totalFare ?: fareResult.totalFare

        val newTrip = Trip(
            id = "TRIP-" + (10000..99999).random(),
            riderId = _currentUser.value.id,
            riderName = _currentUser.value.name,
            riderPhone = _currentUser.value.phone,
            categoryId = category.id,
            categoryName = category.name,
            vehicleCapacity = category.capacity,
            pickup = pickup,
            destination = destination,
            status = TripStatus.REQUESTED,
            estimatedDistanceKm = distance,
            estimatedDurationMins = duration,
            baseFare = baseFare,
            distanceCharge = distanceCharge,
            timeCharge = timeCharge,
            bookingFee = bookingFee,
            surgeMultiplier = surgeMultiplier,
            discountAmount = discountAmount,
            couponCode = appliedCoupon?.code ?: realTimeEstimate?.couponCode,
            estimatedFare = totalFare,
            finalFare = totalFare,
            paymentMethod = paymentMethod,
            paymentStatus = PaymentStatus.PENDING,
            driverCurrentLat = pickup.latitude - 0.008,
            driverCurrentLng = pickup.longitude - 0.006
        )

        _activeTrip.value = newTrip
        recordSearch(destination)

        // Sync to Cloud Firestore & Local Room DB
        scope.launch {
            syncService.syncTripToFirestore(newTrip)
        }

        // Trigger authoritative backend dispatch simulation
        startTripDispatchLifecycle(newTrip)
        return newTrip
    }

    private fun startTripDispatchLifecycle(trip: Trip) {
        tripSimulationJob?.cancel()
        tripSimulationJob = scope.launch {
            // 1. Searching for drivers
            delay(1500)
            _activeTrip.update { it?.copy(status = TripStatus.SEARCHING) }
            _activeTrip.value?.let { syncService.syncTripToFirestore(it) }

            // If driver mode is active, send dispatch offer to driver
            if (_driverProfile.value.isOnline) {
                _incomingDriverOffer.value = _activeTrip.value
                _activeTrip.value?.let { MtaaniNotificationService.notifyDriverNewRideAssigned(context, it) }
            }

            // 2. Assign Driver (e.g. John Mwangi or category-matched driver)
            delay(2500)
            val assignedDriver = _driverProfile.value
            val (vMakeModel, vPlate, vColor) = when (trip.categoryId) {
                "cat_boda" -> Triple("Bajaj Boxer 150 (Motorcycle)", "KMDF 921B", "Midnight Black")
                "cat_xl" -> Triple("Toyota Noah (6 Seater)", "KDG 554X", "Pearl Silver")
                "cat_premium" -> Triple("Mercedes-Benz E250", "KDH 007E", "Obsidian Black")
                "cat_comfort" -> Triple("Toyota Premio (4 Seater)", "KDE 842M", "Metallic Grey")
                else -> Triple("${assignedDriver.vehicleMake} ${assignedDriver.vehicleModel}", assignedDriver.registrationPlate, assignedDriver.vehicleColor)
            }

            _activeTrip.update {
                it?.copy(
                    driverId = assignedDriver.driverId,
                    driverName = assignedDriver.fullName,
                    driverPhone = assignedDriver.phone,
                    driverRating = assignedDriver.rating,
                    vehiclePlate = vPlate,
                    vehicleMakeModel = vMakeModel,
                    vehicleColor = vColor,
                    status = TripStatus.DRIVER_ASSIGNED,
                    acceptedAt = System.currentTimeMillis()
                )
            }
            _activeTrip.value?.let { syncService.syncTripToFirestore(it) }
            _incomingDriverOffer.value = null

            // 3. Driver Arriving (Simulate real-time GPS movement towards pickup)
            delay(2000)
            _activeTrip.update { it?.copy(status = TripStatus.DRIVER_ARRIVING) }

            val waypointsToPickup = NairobiGeospatialEngine.generateRouteWaypoints(
                LocationPoint("Driver Initial", "Road", trip.pickup.latitude - 0.008, trip.pickup.longitude - 0.006),
                trip.pickup,
                stepsCount = 6
            )

            for (point in waypointsToPickup) {
                delay(1200)
                _activeTrip.update {
                    it?.copy(
                        driverCurrentLat = point.latitude,
                        driverCurrentLng = point.longitude
                    )
                }
            }

            // 4. Driver Arrived (Notify Rider via FCM/Notifications)
            delay(1000)
            _activeTrip.update { it?.copy(status = TripStatus.DRIVER_ARRIVED) }
            _activeTrip.value?.let {
                syncService.syncTripToFirestore(it)
                MtaaniNotificationService.notifyRiderDriverArrived(context, it)
            }

            // 5. Trip Started
            delay(2500)
            _activeTrip.update {
                it?.copy(
                    status = TripStatus.TRIP_IN_PROGRESS,
                    startedAt = System.currentTimeMillis()
                )
            }
            _activeTrip.value?.let { syncService.syncTripToFirestore(it) }

            // 6. Active journey towards destination
            val waypointsToDest = NairobiGeospatialEngine.generateRouteWaypoints(trip.pickup, trip.destination, stepsCount = 8)
            for (point in waypointsToDest) {
                delay(1400)
                _activeTrip.update {
                    it?.copy(
                        driverCurrentLat = point.latitude,
                        driverCurrentLng = point.longitude
                    )
                }
            }

            // 7. Trip Completed -> Payment Pending
            delay(1500)
            _activeTrip.update {
                it?.copy(
                    status = TripStatus.TRIP_COMPLETED,
                    completedAt = System.currentTimeMillis()
                )
            }
            _activeTrip.value?.let { syncService.syncTripToFirestore(it) }
            delay(1000)
            _activeTrip.update { it?.copy(status = TripStatus.PAYMENT_PENDING) }
            _activeTrip.value?.let { syncService.syncTripToFirestore(it) }
        }
    }

    // DRIVER CONTROLS FOR ACTIVE TRIP
    fun driverAcceptIncomingOffer() {
        val offer = _incomingDriverOffer.value ?: return
        _incomingDriverOffer.value = null
        _activeTrip.update {
            it?.copy(
                driverId = _driverProfile.value.driverId,
                driverName = _driverProfile.value.fullName,
                driverPhone = _driverProfile.value.phone,
                driverRating = _driverProfile.value.rating,
                vehiclePlate = _driverProfile.value.registrationPlate,
                vehicleMakeModel = "${_driverProfile.value.vehicleMake} ${_driverProfile.value.vehicleModel}",
                vehicleColor = _driverProfile.value.vehicleColor,
                status = TripStatus.DRIVER_ARRIVING,
                acceptedAt = System.currentTimeMillis()
            )
        }
    }

    fun driverDeclineIncomingOffer() {
        _incomingDriverOffer.value = null
    }

    fun driverArrivedAtPickup() {
        _activeTrip.update { it?.copy(status = TripStatus.DRIVER_ARRIVED) }
        _activeTrip.value?.let {
            scope.launch { syncService.syncTripToFirestore(it) }
            MtaaniNotificationService.notifyRiderDriverArrived(context, it)
        }
    }

    fun driverStartTrip() {
        _activeTrip.update {
            it?.copy(
                status = TripStatus.TRIP_IN_PROGRESS,
                startedAt = System.currentTimeMillis()
            )
        }
    }

    fun driverCompleteTrip() {
        val completedTrip = _activeTrip.value ?: return
        val updated = completedTrip.copy(
            status = TripStatus.PAYMENT_PENDING,
            completedAt = System.currentTimeMillis()
        )
        _activeTrip.value = updated
    }

    // PAYMENTS (M-PESA / CASH / WALLET)
    fun processPayment(method: PaymentMethod, phoneNumber: String = _currentUser.value.phone, onComplete: (Boolean, String) -> Unit) {
        val current = _activeTrip.value ?: return
        _activeTrip.update { it?.copy(paymentStatus = PaymentStatus.PROCESSING) }

        scope.launch {
            if (method == PaymentMethod.MPESA) {
                // Real M-Pesa Daraja flow
                val fare = current.finalFare
                var finalReceipt = "QK" + (1000000..9999999).random()

                mpesaService.processRidePayment(phoneNumber, fare, current.id).collect { state ->
                    when (state) {
                        is MpesaPaymentState.Success -> {
                            finalReceipt = state.receiptNumber
                        }
                        is MpesaPaymentState.Failed -> {
                            _activeTrip.update { it?.copy(paymentStatus = PaymentStatus.FAILED) }
                            onComplete(false, state.errorMessage)
                            return@collect
                        }
                        else -> {}
                    }
                }

                val finishedTrip = current.copy(
                    paymentMethod = PaymentMethod.MPESA,
                    paymentStatus = PaymentStatus.SUCCESS,
                    status = TripStatus.PAYMENT_COMPLETED,
                    mpesaReceiptNumber = finalReceipt
                )
                _activeTrip.value = finishedTrip
                _allTrips.update { listOf(finishedTrip) + it }
                syncService.syncTripToFirestore(finishedTrip)

                val commission = finishedTrip.finalFare * 0.18
                val netDriverEarnings = finishedTrip.finalFare - commission

                _driverProfile.update {
                    it.copy(
                        todayEarnings = it.todayEarnings + netDriverEarnings,
                        totalEarnings = it.totalEarnings + netDriverEarnings,
                        walletBalance = it.walletBalance + netDriverEarnings,
                        totalTrips = it.totalTrips + 1
                    )
                }

                _walletTransactions.update {
                    listOf(
                        WalletTransaction(
                            id = "tx_${System.currentTimeMillis()}",
                            title = "Trip Payment - ${finishedTrip.pickup.name} to ${finishedTrip.destination.name}",
                            amount = finishedTrip.finalFare,
                            type = TransactionType.TRIP_PAYMENT,
                            isCredit = false,
                            referenceId = finishedTrip.id
                        )
                    ) + it
                }

                onComplete(true, finalReceipt)
            } else {
                delay(1200)
                val finishedTrip = current.copy(
                    paymentMethod = method,
                    paymentStatus = PaymentStatus.SUCCESS,
                    status = TripStatus.PAYMENT_COMPLETED
                )
                _activeTrip.value = finishedTrip
                _allTrips.update { listOf(finishedTrip) + it }
                syncService.syncTripToFirestore(finishedTrip)
                onComplete(true, "CASH_OK")
            }
        }
    }

    // TRIP RATING & FINISH
    fun submitRiderRating(
        stars: Int,
        feedback: String,
        compliments: List<String> = emptyList(),
        tipAmount: Double = 0.0
    ) {
        val current = _activeTrip.value ?: return
        val ratedTrip = current.copy(
            riderRatingForDriver = stars,
            riderFeedback = feedback,
            riderCompliments = compliments,
            tipAmount = tipAmount
        )
        _allTrips.update { list ->
            list.map { if (it.id == current.id) ratedTrip else it }
        }

        // Recalculate Driver average rating
        val currentDriver = _driverProfile.value
        val newRatingsCount = currentDriver.ratingsCount + 1
        val newAvgRating = (((currentDriver.rating * currentDriver.ratingsCount) + stars) / newRatingsCount)
        val formattedAvg = String.format(java.util.Locale.US, "%.2f", newAvgRating).toDoubleOrNull() ?: newAvgRating

        _driverProfile.update {
            it.copy(
                rating = formattedAvg,
                ratingsCount = newRatingsCount,
                walletBalance = if (tipAmount > 0) it.walletBalance + tipAmount else it.walletBalance,
                todayEarnings = if (tipAmount > 0) it.todayEarnings + tipAmount else it.todayEarnings
            )
        }

        scope.launch {
            // Sync to Firestore Driver profile & reviews subcollection + Trip doc
            syncService.syncRiderRatingToFirestore(
                driverId = current.driverId.ifBlank { currentDriver.driverId },
                tripId = current.id,
                riderId = current.riderId,
                riderName = current.riderName,
                rating = stars,
                feedback = feedback,
                compliments = compliments,
                tipAmount = tipAmount,
                newAverageDriverRating = formattedAvg,
                newDriverRatingsCount = newRatingsCount
            )
            syncService.syncDriverProfile(_driverProfile.value)
        }

        _activeTrip.value = null
    }

    /**
     * Driver submits rating and feedback for the rider / passenger
     */
    fun submitDriverRatingForRider(
        tripId: String,
        stars: Int,
        feedback: String,
        compliments: List<String> = emptyList()
    ) {
        val current = _activeTrip.value
        if (current != null && current.id == tripId) {
            val updatedTrip = current.copy(
                driverRatingForRider = stars,
                driverFeedbackForRider = feedback,
                driverComplimentsForRider = compliments
            )
            _activeTrip.value = updatedTrip
            _allTrips.update { list ->
                list.map { if (it.id == tripId) updatedTrip else it }
            }
        } else {
            _allTrips.update { list ->
                list.map {
                    if (it.id == tripId) it.copy(
                        driverRatingForRider = stars,
                        driverFeedbackForRider = feedback,
                        driverComplimentsForRider = compliments
                    ) else it
                }
            }
        }

        // Recalculate Rider average rating
        val currentRider = _currentUser.value
        val newRatingsCount = currentRider.ratingsCount + 1
        val newAvgRating = (((currentRider.rating * currentRider.ratingsCount) + stars) / newRatingsCount)
        val formattedAvg = String.format(java.util.Locale.US, "%.2f", newAvgRating).toDoubleOrNull() ?: newAvgRating

        _currentUser.update {
            it.copy(
                rating = formattedAvg,
                ratingsCount = newRatingsCount
            )
        }

        scope.launch {
            val riderId = current?.riderId ?: currentRider.id
            val driverId = _driverProfile.value.driverId
            val driverName = _driverProfile.value.fullName

            syncService.syncDriverRatingForRiderToFirestore(
                riderId = riderId,
                tripId = tripId,
                driverId = driverId,
                driverName = driverName,
                rating = stars,
                feedback = feedback,
                compliments = compliments,
                newAverageRiderRating = formattedAvg,
                newRiderRatingsCount = newRatingsCount
            )
            syncService.syncUserProfile(_currentUser.value)
        }
    }

    fun cancelActiveTrip(reason: String) {
        tripSimulationJob?.cancel()
        _activeTrip.update {
            it?.copy(
                status = TripStatus.CANCELLED_BY_RIDER,
                cancellationReason = reason
            )
        }
        _activeTrip.value?.let { cancelled ->
            _allTrips.update { listOf(cancelled) + it }
            scope.launch { syncService.syncTripToFirestore(cancelled) }
        }
        _activeTrip.value = null
        _incomingDriverOffer.value = null
    }

    // SOS & SAFETY
    fun triggerSosAlert(
        customLat: Double? = null,
        customLng: Double? = null,
        onDispatched: ((alertId: String, coordsStr: String) -> Unit)? = null
    ) {
        val currentTrip = _activeTrip.value
        val user = _currentUser.value
        val alertId = "sos_${System.currentTimeMillis()}"

        val lat = customLat ?: currentTrip?.driverCurrentLat ?: currentTrip?.pickup?.latitude ?: -1.286389
        val lng = customLng ?: currentTrip?.driverCurrentLng ?: currentTrip?.pickup?.longitude ?: 36.817223
        val coordsFormatted = "${"%.5f".format(lat)}, ${"%.5f".format(lng)}"
        val address = currentTrip?.pickup?.name ?: "Nairobi Central Urban Zone"

        _activeTrip.update { it?.copy(sosAlertActive = true) }
        _activeTrip.value?.let { scope.launch { syncService.syncTripToFirestore(it) } }

        _auditLogs.update {
            listOf(
                AuditLog(
                    id = "aud_$alertId",
                    adminId = "sys_safety",
                    adminName = "Mtaani 24/7 Safety Command",
                    action = "SOS_EMERGENCY_TRIGGERED",
                    targetResource = currentTrip?.id ?: "LIVE_COORDS_$alertId",
                    details = "🚨 CRITICAL SOS: Rider ${user.name} (${user.phone}) triggered emergency alert at $coordsFormatted ($address). Emergency contact: ${user.emergencyContactName} (${user.emergencyContactPhone})."
                )
            ) + it
        }

        // Sync to Firestore /sos_alerts
        scope.launch {
            syncService.syncSosAlertToFirestore(
                alertId = alertId,
                tripId = currentTrip?.id,
                userId = user.id,
                userName = user.name,
                userPhone = user.phone,
                userRole = user.role.name,
                latitude = lat,
                longitude = lng,
                locationAddress = address,
                driverName = currentTrip?.driverName,
                vehiclePlate = currentTrip?.vehiclePlate,
                emergencyContactName = user.emergencyContactName,
                emergencyContactPhone = user.emergencyContactPhone,
                status = "ACTIVE_DISPATCHED"
            )
        }

        // Trigger local heads-up / system push notification
        MtaaniNotificationService.notifySosAlertTriggered(
            context = context,
            recipientInfo = "${user.emergencyContactName} (${user.emergencyContactPhone})",
            coordinates = coordsFormatted
        )

        onDispatched?.invoke(alertId, coordsFormatted)
    }

    /**
     * Submit post-payment tip for the driver in the transaction flow
     */
    fun submitPostPaymentTip(
        tripId: String,
        tipAmount: Double,
        tipPercentage: Int,
        mpesaPhoneNumber: String = _currentUser.value.phone,
        onComplete: (Boolean, String) -> Unit
    ) {
        val current = _activeTrip.value
        val user = _currentUser.value
        val driver = _driverProfile.value

        if (tipAmount <= 0) {
            onComplete(true, "NO_TIP")
            return
        }

        scope.launch {
            var receipt = "TIP" + (1000000..9999999).random()

            // Update local state
            if (current != null && current.id == tripId) {
                val updated = current.copy(tipAmount = tipAmount)
                _activeTrip.value = updated
                _allTrips.update { list -> list.map { if (it.id == tripId) updated else it } }
            } else {
                _allTrips.update { list ->
                    list.map { if (it.id == tripId) it.copy(tipAmount = tipAmount) else it }
                }
            }

            // Credit driver earnings
            _driverProfile.update {
                it.copy(
                    walletBalance = it.walletBalance + tipAmount,
                    todayEarnings = it.todayEarnings + tipAmount,
                    totalEarnings = it.totalEarnings + tipAmount
                )
            }

            // Record transaction in wallet
            _walletTransactions.update {
                listOf(
                    WalletTransaction(
                        id = "tx_tip_${System.currentTimeMillis()}",
                        title = "Driver Tip ($tipPercentage%) - ${current?.driverName ?: driver.fullName}",
                        amount = tipAmount,
                        type = TransactionType.TRIP_PAYMENT,
                        isCredit = false,
                        referenceId = tripId
                    )
                ) + it
            }

            // Sync to Firestore
            val driverIdToCredit = current?.driverId?.ifBlank { driver.driverId } ?: driver.driverId
            syncService.syncDriverTipToFirestore(
                tripId = tripId,
                driverId = driverIdToCredit,
                riderId = user.id,
                riderName = user.name,
                tipAmount = tipAmount,
                tipPercentage = tipPercentage,
                mpesaReceipt = receipt
            )

            onComplete(true, receipt)
        }
    }

    // DRIVER CONTROLS
    fun toggleDriverOnline() {
        _driverProfile.update { it.copy(isOnline = !it.isOnline) }
        scope.launch { syncService.syncDriverProfile(_driverProfile.value) }
    }

    fun relocateDriverToZone(zone: DemandZone) {
        _driverProfile.update {
            it.copy(
                activeZone = zone.name,
                currentLat = zone.centerLat,
                currentLng = zone.centerLng
            )
        }
        scope.launch { syncService.syncDriverProfile(_driverProfile.value) }
    }

    fun updateDriverDetails(make: String, model: String, year: Int, color: String, plate: String, categoryId: String) {
        _driverProfile.update {
            it.copy(
                vehicleMake = make,
                vehicleModel = model,
                vehicleYear = year,
                vehicleColor = color,
                registrationPlate = plate,
                categoryId = categoryId,
                verificationStatus = DriverVerificationStatus.UNDER_REVIEW
            )
        }
        scope.launch { syncService.syncDriverProfile(_driverProfile.value) }
    }

    fun updateDriverProfileAndVehicle(
        fullName: String,
        phone: String,
        nationalId: String,
        licenseNumber: String,
        vehicleMake: String,
        vehicleModel: String,
        vehicleYear: Int,
        vehicleColor: String,
        registrationPlate: String,
        categoryId: String,
        mpesaPayoutNumber: String
    ) {
        _driverProfile.update {
            it.copy(
                fullName = fullName,
                phone = phone,
                nationalId = nationalId,
                licenseNumber = licenseNumber,
                vehicleMake = vehicleMake,
                vehicleModel = vehicleModel,
                vehicleYear = vehicleYear,
                vehicleColor = vehicleColor,
                registrationPlate = registrationPlate,
                categoryId = categoryId,
                mpesaPayoutNumber = mpesaPayoutNumber,
                verificationStatus = DriverVerificationStatus.UNDER_REVIEW
            )
        }
        scope.launch {
            syncService.syncDriverProfile(_driverProfile.value)
        }
    }

    fun uploadDriverDocument(type: DocumentType, title: String, docNumber: String, expiry: String) {
        val newDoc = DriverDocument(
            id = "doc_${System.currentTimeMillis()}",
            type = type,
            title = title,
            documentNumber = docNumber,
            expiryDate = expiry,
            status = DocumentStatus.PENDING
        )
        _driverProfile.update {
            it.copy(
                documents = it.documents.filter { d -> d.type != type } + newDoc,
                verificationStatus = DriverVerificationStatus.UNDER_REVIEW
            )
        }
        scope.launch { syncService.syncDriverProfile(_driverProfile.value) }
    }

    fun withdrawDriverEarnings(amount: Double, mpesaPhone: String, onResult: (Boolean, String) -> Unit) {
        val currentBal = _driverProfile.value.walletBalance
        if (amount > currentBal) {
            onResult(false, "Insufficient wallet balance")
            return
        }
        scope.launch {
            val payoutResult = mpesaService.processDriverPayout(mpesaPhone, amount)
            if (payoutResult.first) {
                val ref = payoutResult.second
                _driverProfile.update { it.copy(walletBalance = it.walletBalance - amount) }
                _walletTransactions.update {
                    listOf(
                        WalletTransaction(
                            id = "tx_${System.currentTimeMillis()}",
                            title = "M-Pesa B2C Payout to $mpesaPhone",
                            amount = amount,
                            type = TransactionType.DRIVER_PAYOUT,
                            isCredit = false,
                            referenceId = ref
                        )
                    ) + it
                }
                syncService.syncDriverProfile(_driverProfile.value)
                onResult(true, ref)
            } else {
                onResult(false, "M-Pesa payout processing failed")
            }
        }
    }

    // ADMIN OPERATIONS
    fun adminApproveDriver(driverId: String) {
        _allDrivers.update { list ->
            list.map { if (it.driverId == driverId) it.copy(verificationStatus = DriverVerificationStatus.APPROVED) else it }
        }
        if (_driverProfile.value.driverId == driverId) {
            _driverProfile.update { it.copy(verificationStatus = DriverVerificationStatus.APPROVED) }
        }
        _auditLogs.update {
            listOf(
                AuditLog(
                    id = "aud_${System.currentTimeMillis()}",
                    adminId = "adm_ops",
                    adminName = "Operations Admin",
                    action = "DRIVER_APPROVED",
                    targetResource = driverId,
                    details = "Approved driver documents and vehicle for commercial operations"
                )
            ) + it
        }
    }

    fun adminRejectDriver(driverId: String, reason: String) {
        _allDrivers.update { list ->
            list.map { if (it.driverId == driverId) it.copy(verificationStatus = DriverVerificationStatus.REJECTED) else it }
        }
        if (_driverProfile.value.driverId == driverId) {
            _driverProfile.update { it.copy(verificationStatus = DriverVerificationStatus.REJECTED) }
        }
    }

    fun adminSuspendDriver(driverId: String, reason: String) {
        _allDrivers.update { list ->
            list.map { if (it.driverId == driverId) it.copy(verificationStatus = DriverVerificationStatus.SUSPENDED) else it }
        }
    }

    fun adminUpdateCategoryPricing(categoryId: String, base: Double, perKm: Double, perMin: Double, minFare: Double, surge: Double) {
        _vehicleCategories.update { list ->
            list.map { cat ->
                if (cat.id == categoryId) {
                    cat.copy(baseFare = base, perKmRate = perKm, perMinuteRate = perMin, minimumFare = minFare, surgeMultiplier = surge)
                } else cat
            }
        }
        _auditLogs.update {
            listOf(
                AuditLog(
                    id = "aud_${System.currentTimeMillis()}",
                    adminId = "adm_pricing",
                    adminName = "Pricing Officer",
                    action = "CATEGORY_PRICING_UPDATED",
                    targetResource = categoryId,
                    details = "Updated base=$base, perKm=$perKm, min=$minFare, surge=$surge"
                )
            ) + it
        }
    }

    fun adminCreatePromotion(promo: Promotion) {
        _promotions.update { listOf(promo) + it }
    }

    fun adminResolveTicket(ticketId: String, notes: String) {
        _supportTickets.update { list ->
            list.map {
                if (it.id == ticketId) it.copy(status = TicketStatus.RESOLVED, agentNotes = notes, resolvedAt = System.currentTimeMillis()) else it
            }
        }
    }

    fun submitSupportTicket(category: String, subject: String, message: String, tripId: String? = null) {
        val newTicket = SupportTicket(
            id = "TKT-" + (1000..9999).random(),
            userId = _currentUser.value.id,
            userName = _currentUser.value.name,
            userRole = _currentUser.value.role,
            tripId = tripId,
            category = category,
            subject = subject,
            message = message
        )
        _supportTickets.update { listOf(newTicket) + it }
    }

    // REAL-TIME TRIP CHAT METHODS (Firestore /trips/{tripId}/messages)
    fun bindTripChat(tripId: String) {
        chatListener?.remove()

        // Seed initial welcoming message if empty
        if (_activeChatMessages.value.isEmpty()) {
            val trip = _activeTrip.value
            val initialMsgs = if (trip != null) {
                listOf(
                    ChatMessage(
                        id = "msg_welcome_1",
                        tripId = tripId,
                        senderId = trip.driverId.ifEmpty { "drv_john_007" },
                        senderName = trip.driverName.ifEmpty { "John Mwangi" },
                        senderRole = UserRole.DRIVER,
                        text = "Hello ${trip.riderName}! I'm on my way to ${trip.pickup.name} in my ${trip.vehicleColor} ${trip.vehicleMakeModel} (${trip.vehiclePlate}).",
                        timestamp = System.currentTimeMillis() - 60000L,
                        isRead = true
                    )
                )
            } else emptyList()
            _activeChatMessages.value = initialMsgs
        }

        // Attach real-time Firestore snapshot listener
        chatListener = syncService.listenToTripChat(tripId) { messages ->
            if (messages.isNotEmpty()) {
                _activeChatMessages.value = messages
            }
        }
    }

    fun sendChatMessage(text: String, isQuickPreset: Boolean = false) {
        val trip = _activeTrip.value ?: return
        val user = _currentUser.value
        val isDriver = user.role == UserRole.DRIVER

        val newMsg = ChatMessage(
            id = "msg_${System.currentTimeMillis()}",
            tripId = trip.id,
            senderId = if (isDriver) trip.driverId.ifEmpty { "drv_john_007" } else user.id,
            senderName = if (isDriver) trip.driverName.ifEmpty { user.name } else user.name,
            senderRole = if (isDriver) UserRole.DRIVER else UserRole.RIDER,
            text = text.trim(),
            timestamp = System.currentTimeMillis(),
            isRead = false,
            isQuickPreset = isQuickPreset
        )

        // Optimistically update local active chat
        _activeChatMessages.update { it + newMsg }

        // Sync to Cloud Firestore
        scope.launch {
            syncService.sendChatMessage(newMsg)
        }

        // Trigger in-app notification simulation for recipient
        MtaaniNotificationService.notifyNewChatMessage(context, newMsg)
    }

    fun clearChat() {
        chatListener?.remove()
        chatListener = null
        _activeChatMessages.value = emptyList()
    }

    // SCHEDULED FUTURE RIDES (Firestore /scheduled_rides)
    fun scheduleRide(
        pickup: LocationPoint,
        destination: LocationPoint,
        scheduledEpochMillis: Long,
        scheduledDateTimeText: String,
        categoryId: String,
        categoryName: String,
        estimatedFare: Double,
        estimatedDistanceKm: Double,
        estimatedDurationMins: Int,
        paymentMethod: PaymentMethod = PaymentMethod.MPESA,
        specialNotes: String? = null,
        onResult: (Boolean, ScheduledRide) -> Unit
    ) {
        val user = _currentUser.value
        val newScheduledRide = ScheduledRide(
            id = "sch_${System.currentTimeMillis()}",
            riderId = user.id,
            riderName = user.name,
            riderPhone = user.phone,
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
            status = ScheduledRideStatus.SCHEDULED,
            specialNotes = specialNotes
        )

        // Update local list
        _scheduledRides.update { listOf(newScheduledRide) + it }

        // Save to Firestore /scheduled_rides
        scope.launch {
            val success = syncService.saveScheduledRideToFirestore(newScheduledRide)
            // Trigger confirmation and pre-scheduled driver notification alert
            MtaaniNotificationService.notifyScheduledRideApproaching(context, newScheduledRide, isForDriver = false)
            MtaaniNotificationService.notifyScheduledRideApproaching(context, newScheduledRide, isForDriver = true)
            onResult(success, newScheduledRide)
        }
    }

    fun cancelScheduledRide(rideId: String) {
        _scheduledRides.update { list ->
            list.map { if (it.id == rideId) it.copy(status = ScheduledRideStatus.CANCELLED) else it }
        }
        scope.launch {
            syncService.cancelScheduledRideInFirestore(rideId)
        }
    }

    // DRIVER VISUAL EARNINGS & PERFORMANCE DATA GENERATION
    private fun createDefaultWeeklySummary(): DriverWeeklySummary {
        val daily = listOf(
            DriverDailyEarnings("Mon", "Aug 18", 4200.0, 350.0, 3731.0, 9, 7.5, 1400.0),
            DriverDailyEarnings("Tue", "Aug 19", 4800.0, 420.0, 4275.0, 11, 8.0, 1650.0),
            DriverDailyEarnings("Wed", "Aug 20", 3900.0, 200.0, 3398.0, 8, 6.5, 1100.0),
            DriverDailyEarnings("Thu", "Aug 21", 5200.0, 600.0, 4864.0, 12, 8.5, 1900.0),
            DriverDailyEarnings("Fri", "Aug 22", 6800.0, 850.0, 6426.0, 15, 9.5, 2600.0),
            DriverDailyEarnings("Sat", "Aug 23", 5900.0, 700.0, 5538.0, 13, 9.0, 2100.0),
            DriverDailyEarnings("Sun", "Aug 24", 4850.0, 500.0, 4477.0, 10, 7.0, 1500.0)
        )
        val gross = daily.sumOf { it.grossFare }
        val tips = daily.sumOf { it.tipEarnings }
        val net = daily.sumOf { it.netEarnings }
        val platformFee = gross * 0.18
        val trips = daily.sumOf { it.tripsCompleted }
        val hours = daily.sumOf { it.hoursOnline }

        return DriverWeeklySummary(
            weekLabel = "Weekly Summary (18 Aug - 24 Aug 2026)",
            totalGrossFares = gross,
            totalTips = tips,
            totalNetEarnings = net,
            platformFeeDeduction = platformFee,
            totalTrips = trips,
            totalHoursOnline = hours,
            acceptanceRate = 96,
            cancellationRate = 1,
            averageCustomerRating = 4.92,
            dailyBreakdown = daily,
            comparisonWithLastWeekPercent = 14.8,
            bestEarningDay = "Friday (KES 6,426)"
        )
    }

    fun refreshDriverPerformance() {
        val currentBal = _driverProfile.value.todayEarnings
        val defaultSummary = createDefaultWeeklySummary()
        _driverWeeklySummary.value = defaultSummary
    }
}

