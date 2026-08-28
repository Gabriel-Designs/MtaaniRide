package com.example.ui.screens.rider

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.*
import com.example.data.local.SavedPlaceEntity
import com.example.data.repository.FareEngine
import com.example.data.repository.MtaaniRepository
import com.example.data.repository.NairobiGeospatialEngine
import com.example.ui.components.InteractiveNairobiMap
import com.example.ui.components.ScheduleRideDialog
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiderHomeScreen(
    repository: MtaaniRepository,
    onNavigateToRideRequest: () -> Unit = {},
    onNavigateToActiveRide: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSavedPlaces: () -> Unit,
    onNavigateToPromotions: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToSos: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onSwitchToDriverMode: () -> Unit,
    onSwitchToAdminMode: () -> Unit,
    onNavigateToAuth: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val currentUser by repository.currentUser.collectAsState()
    val categories by repository.vehicleCategories.collectAsState()
    val activeTrip by repository.activeTrip.collectAsState()
    val savedPlaces by repository.savedPlaces.collectAsState(initial = emptyList())
    val promotions by repository.promotions.collectAsState()
    val scheduledRides by repository.scheduledRides.collectAsState()

    // Selected Pickup & Destination
    var selectedPickup by remember {
        mutableStateOf(NairobiGeospatialEngine.POPULAR_PLACES[0]) // Westlands default
    }
    var selectedDestination by remember {
        mutableStateOf(NairobiGeospatialEngine.POPULAR_PLACES[1]) // CBD default
    }
    var selectedCategory by remember(categories) {
        mutableStateOf(categories.firstOrNull() ?: VehicleCategory("cat_economy", "Economy", "", 4, 150.0, 35.0, 4.0, 30.0, 200.0))
    }
    var selectedPaymentMethod by remember { mutableStateOf(PaymentMethod.MPESA) }
    var appliedPromo by remember { mutableStateOf<Promotion?>(null) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var isSelectingPickup by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var promoInputCode by remember { mutableStateOf("") }
    var showPromoDialog by remember { mutableStateOf(false) }

    // If there is an active trip, prompt to resume active ride screen
    LaunchedEffect(activeTrip?.status) {
        if (activeTrip != null && activeTrip?.status != TripStatus.PAYMENT_COMPLETED && activeTrip?.status != TripStatus.CANCELLED_BY_RIDER) {
            // Can automatically navigate or display banner
        }
    }

    // Calculated Route & Distance
    val calculatedDistance = remember(selectedPickup, selectedDestination) {
        NairobiGeospatialEngine.calculateRoadDistanceKm(selectedPickup, selectedDestination)
    }
    val calculatedDuration = remember(calculatedDistance) {
        NairobiGeospatialEngine.calculateDurationMinutes(calculatedDistance)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Mtaani",
                                fontWeight = FontWeight.ExtraBold,
                                color = ElectricViolet,
                                fontSize = 20.sp
                            )
                            Text(
                                text = "Ride",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 20.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentEmerald.copy(alpha = 0.15f),
                                modifier = Modifier.padding(start = 6.dp)
                            ) {
                                Text(
                                    text = "RIDER",
                                    color = AccentEmerald,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Hello, ${currentUser.name.split(" ").firstOrNull() ?: "Rider"} 👋",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    // SOS Emergency Quick Button
                    IconButton(
                        onClick = onNavigateToSos,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("rider_sos_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFEBEE),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "SOS", color = Color(0xFFD50000), fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        }
                    }

                    // Profile / Menu icon
                    IconButton(onClick = onNavigateToProfile) {
                        Icon(Icons.Default.AccountCircle, contentDescription = "Profile", tint = ElectricViolet)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("rider_home_scroll"),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Role Quick Switcher Pills (Rider | Driver Mode | Admin Portal)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = true,
                        onClick = { },
                        label = { Text("🚗 Rider Mode", fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = false,
                        onClick = onSwitchToDriverMode,
                        label = { Text("🚖 Driver Dashboard") },
                        modifier = Modifier.testTag("switch_to_driver_mode")
                    )
                    FilterChip(
                        selected = false,
                        onClick = onSwitchToAdminMode,
                        label = { Text("🛡️ Admin Portal") },
                        modifier = Modifier.testTag("switch_to_admin_mode")
                    )
                }
            }

            // Ongoing Active Trip Banner if present
            if (activeTrip != null && activeTrip?.status != TripStatus.PAYMENT_COMPLETED && activeTrip?.status != TripStatus.CANCELLED_BY_RIDER) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clickable { onNavigateToActiveRide() },
                        colors = CardDefaults.cardColors(containerColor = ElectricViolet),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Active Trip in Progress",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "To: ${activeTrip?.destination?.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Status: ${activeTrip?.status?.name?.replace("_", " ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = onNavigateToActiveRide,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = ElectricViolet),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("View Ride", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Interactive Nairobi Map Canvas
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    InteractiveNairobiMap(
                        pickup = selectedPickup,
                        destination = selectedDestination,
                        driverLat = activeTrip?.driverCurrentLat,
                        driverLng = activeTrip?.driverCurrentLng,
                        isDriverMoving = activeTrip?.status == TripStatus.TRIP_IN_PROGRESS || activeTrip?.status == TripStatus.DRIVER_ARRIVING,
                        vehicleCategoryId = activeTrip?.categoryId ?: selectedCategory.id,
                        vehicleCapacity = activeTrip?.vehicleCapacity ?: selectedCategory.capacity,
                        statusText = "$calculatedDistance km • ~ $calculatedDuration mins",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Route Selector Card (Pickup & Destination)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .shadow(4.dp, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Pickup Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    isSelectingPickup = true
                                    showSearchSheet = true
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(AccentEmerald.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(AccentEmerald)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pickup Location",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedPickup.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Default.Edit, contentDescription = "Edit Pickup", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }

                        Divider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                        // Destination Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    isSelectingPickup = false
                                    showSearchSheet = true
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFEBEE)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Place, contentDescription = null, tint = Color(0xFFD50000), modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Where are you going?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricViolet,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = selectedDestination.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Default.Search, contentDescription = "Search Destination", tint = ElectricViolet, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Saved Places Quick Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Places",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateToSavedPlaces) {
                        Text("Manage", color = ElectricViolet, fontSize = 12.sp)
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(savedPlaces) { place ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.clickable {
                                selectedDestination = LocationPoint(place.title, place.address, place.latitude, place.longitude)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    when (place.placeType) {
                                        "HOME" -> Icons.Default.Home
                                        "WORK" -> Icons.Default.Work
                                        "GYM" -> Icons.Default.FitnessCenter
                                        else -> Icons.Default.Star
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = ElectricViolet
                                )
                                Text(
                                    text = place.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Vehicle Category Selection Header
            item {
                Text(
                    text = "Select Vehicle Category",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
                )
            }

            // Vehicle Categories List with dynamic Authoritative Fare Engine calculation
            items(categories) { cat ->
                val fareCalc = FareEngine.calculateFare(
                    category = cat,
                    distanceKm = calculatedDistance,
                    durationMins = calculatedDuration,
                    surgeMultiplier = cat.surgeMultiplier,
                    promotion = appliedPromo
                )
                val isSelected = selectedCategory.id == cat.id

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { selectedCategory = cat }
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .testTag("vehicle_cat_${cat.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) ElectricViolet.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Vehicle Emoji / Icon
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = cat.iconEmoji, fontSize = 24.sp)
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(text = "${cat.capacity}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = "${cat.etaMinutes} min away • ${cat.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "KES ${fareCalc.totalFare.toInt()}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.onSurface
                            )
                            if (fareCalc.discountAmount > 0) {
                                Text(
                                    text = "Save KES ${fareCalc.discountAmount.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Promo Code & Payment Method Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Promo Button
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showPromoDialog = true },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.LocalOffer, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(18.dp))
                            Text(
                                text = appliedPromo?.let { "Code: ${it.code}" } ?: "Add Promo Code",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (appliedPromo != null) AccentEmerald else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Payment Method Toggle
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedPaymentMethod = when (selectedPaymentMethod) {
                                    PaymentMethod.MPESA -> PaymentMethod.CASH
                                    PaymentMethod.CASH -> PaymentMethod.WALLET
                                    PaymentMethod.WALLET -> PaymentMethod.MPESA
                                }
                            },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                when (selectedPaymentMethod) {
                                    PaymentMethod.MPESA -> Icons.Default.PhoneAndroid
                                    PaymentMethod.CASH -> Icons.Default.Payments
                                    PaymentMethod.WALLET -> Icons.Default.AccountBalanceWallet
                                },
                                contentDescription = null,
                                tint = if (selectedPaymentMethod == PaymentMethod.MPESA) AccentEmerald else ElectricViolet,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = selectedPaymentMethod.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Primary Booking Action Button
            item {
                val activeFare = FareEngine.calculateFare(
                    selectedCategory,
                    calculatedDistance,
                    calculatedDuration,
                    selectedCategory.surgeMultiplier,
                    appliedPromo
                )

                Button(
                    onClick = {
                        coroutineScope.launch {
                            repository.withLoading(
                                title = "Confirming Ride Request...",
                                message = "Connecting to Nairobi dispatch & locating nearest ${selectedCategory.name}...",
                                delayBeforeActionMs = 1000
                            ) {
                                repository.requestRide(
                                    pickup = selectedPickup,
                                    destination = selectedDestination,
                                    category = selectedCategory,
                                    paymentMethod = selectedPaymentMethod,
                                    appliedCoupon = appliedPromo
                                )
                            }
                            onNavigateToActiveRide()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 16.dp)
                        .testTag("confirm_mtaani_ride_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Confirm ${selectedCategory.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "KES ${activeFare.totalFare.toInt()}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }

            // Schedule for Later Option Button
            item {
                OutlinedButton(
                    onClick = { showScheduleDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 16.dp)
                        .testTag("schedule_for_later_btn"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricViolet)
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Schedule for Later (Airport, Commute, etc.)", fontWeight = FontWeight.Bold)
                }
            }

            // Rider Scheduled Rides Section
            if (scheduledRides.any { it.status == ScheduledRideStatus.SCHEDULED }) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("📅 Your Scheduled Trips", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        scheduledRides.filter { it.status == ScheduledRideStatus.SCHEDULED }.forEach { ride ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ElectricViolet.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = ride.scheduledDateTimeText,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = ElectricViolet,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        TextButton(
                                            onClick = { repository.cancelScheduledRide(ride.id) },
                                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFD50000))
                                        ) {
                                            Text("Cancel", fontSize = 11.sp)
                                        }
                                    }
                                    Text("From: ${ride.pickup.name}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("To: ${ride.destination.name}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${ride.categoryName} • ${ride.paymentMethod.name}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("KES %,.0f".format(ride.estimatedFare), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AccentEmerald)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search BottomSheet Modal
        if (showSearchSheet) {
            ModalBottomSheet(
                onDismissRequest = {
                    showSearchSheet = false
                    searchQuery = ""
                },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("nairobi_places_search_sheet")
                ) {
                    Text(
                        text = if (isSelectingPickup) "Select Pickup Point" else "Select Destination",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search Nairobi places (e.g. Westlands, JKIA, CBD)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("places_search_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val searchResults = remember(searchQuery) {
                        NairobiGeospatialEngine.searchPlaces(searchQuery)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(searchResults) { place ->
                            ListItem(
                                headlineContent = { Text(place.name, fontWeight = FontWeight.Bold) },
                                supportingContent = { Text(place.address, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingContent = {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Place, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (isSelectingPickup) {
                                            selectedPickup = place
                                        } else {
                                            selectedDestination = place
                                        }
                                        showSearchSheet = false
                                        searchQuery = ""
                                    }
                            )
                            Divider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        // Promo Code Dialog
        if (showPromoDialog) {
            AlertDialog(
                onDismissRequest = { showPromoDialog = false },
                title = { Text("Apply Promo Code") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Available Offers in Nairobi:")
                        promotions.forEach { p ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        appliedPromo = p
                                        showPromoDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(p.code, fontWeight = FontWeight.Bold, color = ElectricViolet)
                                        Text(p.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Apply", color = AccentEmerald, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = promoInputCode,
                            onValueChange = { promoInputCode = it.uppercase() },
                            placeholder = { Text("Enter Code (e.g. MTAANI50)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val found = promotions.find { it.code.equals(promoInputCode.trim(), ignoreCase = true) }
                            if (found != null) {
                                appliedPromo = found
                            }
                            showPromoDialog = false
                        }
                    ) {
                        Text("Confirm")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPromoDialog = false }) { Text("Cancel") }
                }
            )
        }

        // Schedule Ride Modal Dialog
        if (showScheduleDialog) {
            ScheduleRideDialog(
                repository = repository,
                currentPickup = selectedPickup,
                currentDestination = selectedDestination,
                onDismiss = { showScheduleDialog = false },
                onRideScheduled = {
                    showScheduleDialog = false
                }
            )
        }
    }
}
