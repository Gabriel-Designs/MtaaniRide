package com.example.ui.screens.driver

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.data.repository.MtaaniRepository
import com.example.ui.components.InteractiveNairobiMap
import com.example.ui.components.TripChatDialog
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverHomeScreen(
    repository: MtaaniRepository,
    onNavigateToDocuments: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToPerformance: () -> Unit = {},
    onNavigateToSupport: () -> Unit,
    onSwitchToRiderMode: () -> Unit,
    onSwitchToAdminMode: () -> Unit,
    onNavigateToAuth: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val driverProfile by repository.driverProfile.collectAsState()
    val activeTrip by repository.activeTrip.collectAsState()
    val incomingOffer by repository.incomingDriverOffer.collectAsState()
    val scheduledRides by repository.scheduledRides.collectAsState()
    val demandZones by repository.demandZones.collectAsState()

    var showHeatmapOverlay by remember { mutableStateOf(true) }
    var selectedDemandZone by remember { mutableStateOf<DemandZone?>(null) }

    var showAcceptDialog by remember { mutableStateOf(false) }
    var showRatePassengerDialog by remember { mutableStateOf(false) }
    var showChatDialog by remember { mutableStateOf(false) }
    var lastCompletedTripForRating by remember { mutableStateOf<Trip?>(null) }

    LaunchedEffect(incomingOffer) {
        if (incomingOffer != null) {
            showAcceptDialog = true
        }
    }

    LaunchedEffect(activeTrip?.status) {
        if (activeTrip?.status == TripStatus.PAYMENT_COMPLETED && activeTrip?.driverRatingForRider == null) {
            lastCompletedTripForRating = activeTrip
            showRatePassengerDialog = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Mtaani", fontWeight = FontWeight.ExtraBold, color = ElectricViolet, fontSize = 20.sp)
                            Text("Driver", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ElectricViolet.copy(alpha = 0.15f),
                                modifier = Modifier.padding(start = 6.dp)
                            ) {
                                Text(
                                    text = "PARTNER",
                                    color = ElectricViolet,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${driverProfile.fullName} • ${driverProfile.registrationPlate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    // Wallet shortcut button
                    IconButton(onClick = onNavigateToWallet) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Wallet", tint = AccentEmerald)
                    }
                    // Document verification status shortcut
                    IconButton(onClick = onNavigateToDocuments) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = "Documents", tint = ElectricViolet)
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("driver_home_scroll"),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Switcher Pills
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onSwitchToRiderMode,
                        label = { Text("🚗 Rider Mode") },
                        modifier = Modifier.testTag("driver_to_rider_mode")
                    )
                    FilterChip(
                        selected = true,
                        onClick = { },
                        label = { Text("🚖 Driver Partner", fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = false,
                        onClick = onSwitchToAdminMode,
                        label = { Text("🛡️ Admin Portal") }
                    )
                }
            }

            // Online / Offline Toggle Banner
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .shadow(4.dp, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(
                        containerColor = if (driverProfile.isOnline) AccentEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (driverProfile.isOnline) AccentEmerald else Color.Gray)
                            )
                            Column {
                                Text(
                                    text = if (driverProfile.isOnline) "YOU ARE ONLINE" else "YOU ARE OFFLINE",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = if (driverProfile.isOnline) AccentEmerald else Color.Gray
                                )
                                Text(
                                    text = if (driverProfile.isOnline) "Ready to receive dispatch requests in ${driverProfile.activeZone}" else "Go online to start receiving rides",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = driverProfile.isOnline,
                            onCheckedChange = { repository.toggleDriverOnline() },
                            modifier = Modifier.testTag("driver_online_toggle")
                        )
                    }
                }
            }

            // Daily Performance & Earnings Metrics Grid
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Today's Net Earnings
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Today's Earnings", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "KES ${driverProfile.todayEarnings.toInt()}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = AccentEmerald
                            )
                            Text("${driverProfile.totalTrips} completed rides", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // Rating & Acceptance Rate
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Driver Rating", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${driverProfile.rating}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text("${driverProfile.acceptanceRate}% acceptance rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Visual Performance & Weekly Earnings Dashboard Shortcut Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onNavigateToPerformance() }
                        .testTag("driver_performance_analytics_banner"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = ElectricViolet.copy(alpha = 0.2f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.BarChart, contentDescription = null, tint = ElectricViolet)
                                }
                            }
                            Column {
                                Text("Earnings & Performance Visualizer", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Weekly breakdown, daily trends & goals", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ElectricViolet)
                    }
                }
            }

            // Upcoming Scheduled Pickups Section for Driver
            if (scheduledRides.any { it.status == ScheduledRideStatus.SCHEDULED }) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("⏰ Upcoming Scheduled Pickups", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${scheduledRides.count { it.status == ScheduledRideStatus.SCHEDULED }} reserved", fontSize = 11.sp, color = ElectricViolet)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        scheduledRides.filter { it.status == ScheduledRideStatus.SCHEDULED }.forEach { ride ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ride.scheduledDateTimeText, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElectricViolet)
                                        Text("${ride.pickup.name} ➔ ${ride.destination.name}", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Passenger: ${ride.riderName} (${ride.riderPhone})", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("KES %,.0f".format(ride.estimatedFare), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AccentEmerald)
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Nairobi Driver Navigation Map with Historical Demand Heatmap Overlay
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("driver_demand_heatmap_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        // Header with Title and Heatmap Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(Color(0xFFFF5722).copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = Color(0xFFFF5722),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Nairobi Demand Heatmap",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Live historical clusters & surge multipliers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Heatmap Overlay Toggle Chip
                            FilterChip(
                                selected = showHeatmapOverlay,
                                onClick = { showHeatmapOverlay = !showHeatmapOverlay },
                                label = {
                                    Text(
                                        if (showHeatmapOverlay) "Heatmap ON" else "Heatmap OFF",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (showHeatmapOverlay) Icons.Default.Layers else Icons.Default.LayersClear,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (showHeatmapOverlay) Color(0xFFFF5722) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFFF5722).copy(alpha = 0.15f),
                                    selectedLabelColor = Color(0xFFFF5722)
                                ),
                                modifier = Modifier.testTag("toggle_heatmap_overlay_chip")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Interactive Map with Heatmap Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        ) {
                            InteractiveNairobiMap(
                                pickup = activeTrip?.pickup,
                                destination = activeTrip?.destination,
                                driverLat = driverProfile.currentLat,
                                driverLng = driverProfile.currentLng,
                                isDriverMoving = activeTrip?.status == TripStatus.TRIP_IN_PROGRESS || activeTrip?.status == TripStatus.DRIVER_ARRIVING,
                                showHeatmapOverlay = showHeatmapOverlay,
                                demandZones = demandZones,
                                selectedZone = selectedDemandZone,
                                onZoneClick = { zone ->
                                    selectedDemandZone = if (selectedDemandZone?.id == zone.id) null else zone
                                },
                                statusText = if (activeTrip != null) {
                                    "Active Ride: ${activeTrip?.status?.name}"
                                } else if (selectedDemandZone != null) {
                                    "Target: ${selectedDemandZone?.name} (${selectedDemandZone?.surgeMultiplier}x Surge)"
                                } else {
                                    "Patrolling ${driverProfile.activeZone}"
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // High Demand Hotspots Carousel Header
                        Text(
                            text = "Historical High-Demand Corridors (Tap to relocate patrol)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        // High Demand Hotspots Carousel
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(demandZones.sortedByDescending { it.surgeMultiplier }) { zone ->
                                val isSelected = selectedDemandZone?.id == zone.id
                                val isCurrentZone = driverProfile.activeZone.equals(zone.name, ignoreCase = true)

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        Color(0xFFFF5722).copy(alpha = 0.12f)
                                    } else if (isCurrentZone) {
                                        AccentEmerald.copy(alpha = 0.08f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected || isCurrentZone) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            Color(0xFFFF5722)
                                        } else if (isCurrentZone) {
                                            AccentEmerald
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .clickable {
                                            selectedDemandZone = if (isSelected) null else zone
                                        }
                                        .testTag("demand_zone_chip_${zone.id}")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = zone.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (zone.surgeMultiplier >= 1.8) Color(0xFFD50000) else Color(0xFFFF9800)
                                            ) {
                                                Text(
                                                    text = "⚡ ${zone.surgeMultiplier}x",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = "${zone.historicalRequestCount} reqs/hr • ${zone.demandLevel.label}",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(6.dp))

                                        if (isCurrentZone) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = AccentEmerald.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = "✓ Active Patrol Zone",
                                                    color = AccentEmerald,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    repository.relocateDriverToZone(zone)
                                                    selectedDemandZone = zone
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.height(28.dp),
                                                shape = RoundedCornerShape(6.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                                            ) {
                                                Text("Relocate Here", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Detailed Zone Inspection Banner (if a zone is clicked)
                        selectedDemandZone?.let { zone ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFF5722).copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color(0xFFFF5722).copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Targeting ${zone.name} Hotspot",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color(0xFFFF5722)
                                        )
                                        Text(
                                            text = "Historical peak: 07:00-09:30 & 16:30-20:30 • Boost earnings by ~${((zone.surgeMultiplier - 1.0) * 100).toInt()}% per trip",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { selectedDemandZone = null },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active Driver Ride Controls (if trip in progress)
            if (activeTrip != null && activeTrip?.status != TripStatus.PAYMENT_COMPLETED && activeTrip?.status != TripStatus.CANCELLED_BY_RIDER) {
                val trip = activeTrip!!
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(2.dp, ElectricViolet)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Active Passenger Order", fontWeight = FontWeight.Bold, color = ElectricViolet)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AccentEmerald.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = trip.status.name.replace("_", " "),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = AccentEmerald,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            ListItem(
                                headlineContent = { Text(trip.riderName, fontWeight = FontWeight.Bold) },
                                supportingContent = { Text("Tel: ${trip.riderPhone}") },
                                leadingContent = {
                                    Surface(shape = CircleShape, color = ElectricViolet.copy(alpha = 0.15f), modifier = Modifier.size(40.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = ElectricViolet)
                                        }
                                    }
                                }
                            )

                            Text("Pickup: ${trip.pickup.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("Drop-off: ${trip.destination.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("Fare: KES ${trip.estimatedFare.toInt()} (${trip.paymentMethod.name})", fontWeight = FontWeight.Bold, color = ElectricViolet)

                            // Quick In-Trip Real-time Chat Button
                            OutlinedButton(
                                onClick = { showChatDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("driver_open_chat_btn"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricViolet)
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Chat with ${trip.riderName}", fontWeight = FontWeight.Bold)
                            }

                            // State Transition Buttons for Driver
                            when (trip.status) {
                                TripStatus.DRIVER_ASSIGNED, TripStatus.DRIVER_ARRIVING -> {
                                    Button(
                                        onClick = { repository.driverArrivedAtPickup() },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                                    ) {
                                        Text("I Have Arrived at Pickup Point", fontWeight = FontWeight.Bold)
                                    }
                                }
                                TripStatus.DRIVER_ARRIVED -> {
                                    Button(
                                        onClick = { repository.driverStartTrip() },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                                    ) {
                                        Text("Start Trip (Passenger in Vehicle)", fontWeight = FontWeight.Bold)
                                    }
                                }
                                TripStatus.TRIP_IN_PROGRESS -> {
                                    Button(
                                        onClick = { repository.driverCompleteTrip() },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF))
                                    ) {
                                        Text("Complete Trip at Destination", fontWeight = FontWeight.Bold)
                                    }
                                }
                                TripStatus.PAYMENT_PENDING -> {
                                    Text("Waiting for Passenger M-Pesa Confirmation...", fontWeight = FontWeight.Bold, color = AccentEmerald)
                                }
                                else -> {}
                            }
                        }
                    }
                }
            }
        }

        // Incoming Ride Dispatch Offer Modal Dialog
        if (showAcceptDialog && incomingOffer != null) {
            val offer = incomingOffer!!
            AlertDialog(
                onDismissRequest = { },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AccentEmerald)
                        Text("New Ride Request!")
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Estimated Earnings: KES ${(offer.estimatedFare * 0.82).toInt()}",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = AccentEmerald
                        )
                        Text("Passenger: ${offer.riderName} (4.9 ★)", fontWeight = FontWeight.SemiBold)
                        Text("Pickup: ${offer.pickup.name}", style = MaterialTheme.typography.bodySmall)
                        Text("Destination: ${offer.destination.name}", style = MaterialTheme.typography.bodySmall)
                        Text("Distance: ${offer.estimatedDistanceKm} km • ~ ${offer.estimatedDurationMins} mins", style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            repository.driverAcceptIncomingOffer()
                            showAcceptDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                        modifier = Modifier.testTag("driver_accept_ride_button")
                    ) {
                        Text("Accept Ride", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            repository.driverDeclineIncomingOffer()
                            showAcceptDialog = false
                        }
                    ) {
                        Text("Decline")
                    }
                }
            )
        }

        // Driver Rating for Rider Modal Dialog
        if (showRatePassengerDialog && (lastCompletedTripForRating != null || activeTrip != null)) {
            val tripToRate = lastCompletedTripForRating ?: activeTrip!!
            DriverPassengerRatingDialog(
                trip = tripToRate,
                onDismiss = {
                    showRatePassengerDialog = false
                    lastCompletedTripForRating = null
                },
                onSubmit = { stars, feedback, compliments ->
                    repository.submitDriverRatingForRider(
                        tripId = tripToRate.id,
                        stars = stars,
                        feedback = feedback,
                        compliments = compliments
                    )
                    showRatePassengerDialog = false
                    lastCompletedTripForRating = null
                }
            )
        }

        // Real-time In-Trip Chat Dialog
        if (showChatDialog && activeTrip != null) {
            TripChatDialog(
                trip = activeTrip!!,
                repository = repository,
                onDismiss = { showChatDialog = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverPassengerRatingDialog(
    trip: Trip,
    onDismiss: () -> Unit,
    onSubmit: (Int, String, List<String>) -> Unit
) {
    var ratingStars by remember { mutableIntStateOf(5) }
    var feedbackText by remember { mutableStateOf("") }
    val selectedCompliments = remember { mutableStateListOf<String>() }

    val passengerCompliments = listOf(
        "⭐️ Polite & Respectful",
        "⏱️ Punctual at Pickup",
        "✨ Clean & Pleasant",
        "📍 Accurate Pickup Pin",
        "💬 Great Passenger"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFB300))
                Text("Rate Passenger", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Rider Profile Details
                ListItem(
                    headlineContent = { Text(trip.riderName, fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Fare: KES ${trip.finalFare.toInt()} (${trip.paymentMethod.name})") },
                    leadingContent = {
                        Surface(
                            shape = CircleShape,
                            color = ElectricViolet.copy(alpha = 0.15f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = ElectricViolet)
                            }
                        }
                    }
                )

                Text(
                    text = "How was your experience driving ${trip.riderName}?",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                // Star Selection
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    for (i in 1..5) {
                        IconButton(
                            onClick = { ratingStars = i },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                if (i <= ratingStars) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Star $i",
                                tint = if (i <= ratingStars) Color(0xFFFFB300) else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                Text(
                    text = when (ratingStars) {
                        5 -> "⭐ 5.0 - Great Passenger!"
                        4 -> "⭐ 4.0 - Good Rider"
                        3 -> "⭐ 3.0 - Average Experience"
                        2 -> "⭐ 2.0 - Difficult Passenger"
                        else -> "⭐ 1.0 - Poor Experience"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = ElectricViolet,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                // Rider Compliments Chips
                Text("Passenger Compliments:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    passengerCompliments.forEach { comp ->
                        val isSelected = selectedCompliments.contains(comp)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) selectedCompliments.remove(comp) else selectedCompliments.add(comp)
                            },
                            label = { Text(comp, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricViolet,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                // Driver Notes / Feedback
                OutlinedTextField(
                    value = feedbackText,
                    onValueChange = { feedbackText = it },
                    label = { Text("Notes for Passenger Profile") },
                    placeholder = { Text("e.g. Passenger was ready at pickup, very friendly...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(ratingStars, feedbackText.trim(), selectedCompliments.toList())
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier.testTag("submit_driver_rating_button")
            ) {
                Text("Submit & Save to Firestore", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Skip")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverVerificationScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    onNavigateToProfileSetup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val driverProfile by repository.driverProfile.collectAsState()
    var showUploadModal by remember { mutableStateOf(false) }
    var selectedDocType by remember { mutableStateOf(DocumentType.DRIVING_LICENSE) }
    var docNumberInput by remember { mutableStateOf("") }
    var docExpiryInput by remember { mutableStateOf("31 Dec 2027") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Driver Documents & KYC") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Account Verification Status", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = driverProfile.verificationStatus.name.replace("_", " "),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = when (driverProfile.verificationStatus) {
                                DriverVerificationStatus.APPROVED -> AccentEmerald
                                DriverVerificationStatus.UNDER_REVIEW -> Color(0xFFFF9800)
                                else -> Color(0xFFD50000)
                            }
                        )
                        Text(
                            text = "Vehicle: ${driverProfile.vehicleMake} ${driverProfile.vehicleModel} (${driverProfile.vehicleYear}) • ${driverProfile.registrationPlate}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Camera Setup Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ElectricViolet.copy(alpha = 0.08f)),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, ElectricViolet)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Camera Photo & Document Scanner", fontWeight = FontWeight.Bold, color = ElectricViolet)
                            Text("Capture your driver selfie, vehicle details, and scan official NTSA compliance docs.", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onNavigateToProfileSetup,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open", fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                Text("Required Documents Checklist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(driverProfile.documents) { doc ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.title, fontWeight = FontWeight.Bold)
                            Text("No: ${doc.documentNumber} • Exp: ${doc.expiryDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when (doc.status) {
                                DocumentStatus.APPROVED -> AccentEmerald.copy(alpha = 0.15f)
                                DocumentStatus.PENDING -> Color(0xFFFFF3E0)
                                else -> Color(0xFFFFEBEE)
                            }
                        ) {
                            Text(
                                text = doc.status.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = when (doc.status) {
                                    DocumentStatus.APPROVED -> AccentEmerald
                                    DocumentStatus.PENDING -> Color(0xFFFF9800)
                                    else -> Color(0xFFD50000)
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { showUploadModal = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload New / Renewed Document", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showUploadModal) {
            AlertDialog(
                onDismissRequest = { showUploadModal = false },
                title = { Text("Upload Compliance Document") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Document Type:")
                        listOf(
                            DocumentType.DRIVING_LICENSE to "Driving License (Class B/C)",
                            DocumentType.VEHICLE_INSURANCE to "PSV Insurance Certificate",
                            DocumentType.VEHICLE_INSPECTION to "NTSA Vehicle Inspection",
                            DocumentType.POLICE_CLEARANCE to "Police Clearance Certificate"
                        ).forEach { (type, label) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { selectedDocType = type }
                            ) {
                                RadioButton(selected = selectedDocType == type, onClick = { selectedDocType = type })
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        OutlinedTextField(
                            value = docNumberInput,
                            onValueChange = { docNumberInput = it },
                            label = { Text("Document Reference Number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = docExpiryInput,
                            onValueChange = { docExpiryInput = it },
                            label = { Text("Expiry Date") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            repository.uploadDriverDocument(
                                type = selectedDocType,
                                title = selectedDocType.name.replace("_", " "),
                                docNumber = docNumberInput,
                                expiry = docExpiryInput
                            )
                            showUploadModal = false
                        }
                    ) {
                        Text("Submit for Review")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showUploadModal = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverWalletScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val driverProfile by repository.driverProfile.collectAsState()
    val transactions by repository.walletTransactions.collectAsState()

    var showWithdrawDialog by remember { mutableStateOf(false) }
    var withdrawAmountInput by remember { mutableStateOf("3000") }
    var withdrawPhoneInput by remember { mutableStateOf(driverProfile.mpesaPayoutNumber) }
    var withdrawSuccessMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Driver Wallet & Earnings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Balance Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Available Payout Balance", color = Color.White.copy(alpha = 0.8f))
                        Text(
                            text = "KES ${driverProfile.walletBalance.toInt()}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = "Platform Commission: 18% automatically deducted • Daily automated M-Pesa B2C payouts",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )

                        Button(
                            onClick = { showWithdrawDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Withdraw to M-Pesa Instantly", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            // Withdraw status message
            if (withdrawSuccessMsg != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AccentEmerald.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = withdrawSuccessMsg!!,
                            fontWeight = FontWeight.Bold,
                            color = AccentEmerald,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                Text("Recent Earnings & Transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(transactions) { tx ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Ref: ${tx.referenceId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${if (tx.isCredit) "+" else "-"} KES ${tx.amount.toInt()}",
                            fontWeight = FontWeight.ExtraBold,
                            color = if (tx.isCredit) AccentEmerald else ElectricViolet
                        )
                    }
                }
            }
        }

        if (showWithdrawDialog) {
            AlertDialog(
                onDismissRequest = { showWithdrawDialog = false },
                title = { Text("M-Pesa B2C Payout") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Enter amount to transfer to your registered M-Pesa line:")
                        OutlinedTextField(
                            value = withdrawAmountInput,
                            onValueChange = { withdrawAmountInput = it },
                            label = { Text("Amount (KES)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = withdrawPhoneInput,
                            onValueChange = { withdrawPhoneInput = it },
                            label = { Text("M-Pesa Mobile Number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val amt = withdrawAmountInput.toDoubleOrNull() ?: 0.0
                            repository.withdrawDriverEarnings(amt, withdrawPhoneInput) { success, ref ->
                                if (success) {
                                    withdrawSuccessMsg = "Successfully transferred KES ${amt.toInt()} to $withdrawPhoneInput. Ref: $ref"
                                }
                            }
                            showWithdrawDialog = false
                        }
                    ) {
                        Text("Confirm Payout")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showWithdrawDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}
