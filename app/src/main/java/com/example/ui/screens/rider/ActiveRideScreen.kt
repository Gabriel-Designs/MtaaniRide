package com.example.ui.screens.rider

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import com.example.core.model.Trip
import com.example.core.model.TripStatus
import com.example.data.repository.MtaaniRepository
import com.example.ui.components.InteractiveNairobiMap
import com.example.ui.components.MtaaniGoogleMapView
import com.example.ui.components.TripChatDialog
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveRideScreen(
    repository: MtaaniRepository,
    onNavigateToPayment: () -> Unit,
    onNavigateToRating: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToSos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeTrip by repository.activeTrip.collectAsState()

    var showCancelDialog by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showSosDialog by remember { mutableStateOf(false) }
    var showChatDialog by remember { mutableStateOf(false) }
    var sosTriggeredSuccess by remember { mutableStateOf(false) }
    var sosAlertId by remember { mutableStateOf<String?>(null) }
    var cancelReason by remember { mutableStateOf("Changed plans") }
    val currentUser by repository.currentUser.collectAsState()

    // If trip reached PAYMENT_PENDING or PAYMENT_COMPLETED, transition to payment/rating
    LaunchedEffect(activeTrip?.status) {
        if (activeTrip?.status == TripStatus.PAYMENT_PENDING) {
            onNavigateToPayment()
        } else if (activeTrip?.status == TripStatus.PAYMENT_COMPLETED) {
            onNavigateToRating()
        }
    }

    if (activeTrip == null) {
        // Empty / No Active Trip Screen
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Active Trip") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No active trip currently in progress", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onNavigateBack) {
                        Text("Book a New Ride")
                    }
                }
            }
        }
        return
    }

    val trip = activeTrip!!

    var milestoneMessage by remember { mutableStateOf<String?>(null) }
    var milestoneIcon by remember { mutableStateOf(Icons.Default.Info) }
    var milestoneColor by remember { mutableStateOf(ElectricViolet) }
    var showMilestoneBanner by remember { mutableStateOf(false) }

    val statusColor = when (trip.status) {
        TripStatus.REQUESTED, TripStatus.SEARCHING -> Color(0xFFFF9800)
        TripStatus.DRIVER_ASSIGNED, TripStatus.DRIVER_ARRIVING -> ElectricViolet
        TripStatus.DRIVER_ARRIVED -> AccentEmerald
        TripStatus.TRIP_IN_PROGRESS -> Color(0xFF00B0FF)
        TripStatus.TRIP_COMPLETED, TripStatus.PAYMENT_PENDING, TripStatus.PAYMENT_COMPLETED -> AccentEmerald
        else -> Color.Gray
    }

    val statusTitle = when (trip.status) {
        TripStatus.REQUESTED -> "Finding Nearby Drivers..."
        TripStatus.SEARCHING -> "Connecting to Best Driver..."
        TripStatus.DRIVER_ASSIGNED -> "Driver Assigned!"
        TripStatus.DRIVER_ARRIVING -> "Driver is on the way"
        TripStatus.DRIVER_ARRIVED -> "Driver has arrived at pickup"
        TripStatus.TRIP_IN_PROGRESS -> "On the way to destination"
        TripStatus.TRIP_COMPLETED -> "Trip Completed"
        TripStatus.PAYMENT_PENDING -> "Completing Payment..."
        TripStatus.PAYMENT_COMPLETED -> "Payment Confirmed"
        TripStatus.CANCELLED_BY_RIDER -> "Trip Cancelled"
        else -> trip.status.name
    }

    // Trigger milestone notification banner whenever trip status changes
    LaunchedEffect(trip.status) {
        val (msg, icon, color) = when (trip.status) {
            TripStatus.REQUESTED, TripStatus.SEARCHING -> Triple("Locating best verified driver near pickup...", Icons.Default.Radar, Color(0xFFFF9800))
            TripStatus.DRIVER_ASSIGNED -> Triple("Driver Assigned! ${trip.driverName} accepted your trip", Icons.Default.CheckCircle, AccentEmerald)
            TripStatus.DRIVER_ARRIVING -> Triple("Driver is heading to pickup in ${trip.vehicleMakeModel} (${trip.vehiclePlate})", Icons.Default.DirectionsCar, ElectricViolet)
            TripStatus.DRIVER_ARRIVED -> Triple("Driver has arrived! Meet ${trip.driverName} at pickup point", Icons.Default.Place, AccentEmerald)
            TripStatus.TRIP_IN_PROGRESS -> Triple("Trip Started! En route to ${trip.destination.name}", Icons.Default.Navigation, Color(0xFF00B0FF))
            TripStatus.TRIP_COMPLETED -> Triple("Trip Completed! Arrived safely at destination", Icons.Default.Flag, AccentEmerald)
            TripStatus.PAYMENT_PENDING -> Triple("Trip completed. Proceed to payment", Icons.Default.Payment, AccentEmerald)
            else -> Triple(null, Icons.Default.Info, ElectricViolet)
        }
        if (msg != null) {
            milestoneMessage = msg
            milestoneIcon = icon
            milestoneColor = color
            showMilestoneBanner = true
            delay(4500)
            showMilestoneBanner = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        AnimatedContent(
                            targetState = statusTitle to statusColor,
                            transitionSpec = {
                                (slideInVertically { -it / 2 } + fadeIn(animationSpec = tween(300)))
                                    .togetherWith(slideOutVertically { it / 2 } + fadeOut(animationSpec = tween(200)))
                            },
                            label = "top_bar_title_anim"
                        ) { (title, color) ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        }
                        Text(
                            text = "Trip ID: ${trip.id}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Share trip button
                    IconButton(onClick = { showShareSheet = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Share Trip", tint = ElectricViolet)
                    }
                    // SOS Emergency Button
                    IconButton(
                        onClick = { showSosDialog = true },
                        modifier = Modifier.testTag("active_ride_sos_btn")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFEBEE),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("SOS", color = Color(0xFFD50000), fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("active_ride_screen")
        ) {
            // Live Interactive Google Map View (Rider & Driver Real-time GPS Tracking)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                MtaaniGoogleMapView(
                    riderLocation = trip.pickup,
                    driverLat = trip.driverCurrentLat,
                    driverLng = trip.driverCurrentLng,
                    destination = trip.destination,
                    vehicleCategoryId = trip.categoryId,
                    vehicleCapacity = trip.vehicleCapacity,
                    tripStatus = trip.status,
                    modifier = Modifier.fillMaxSize()
                )

                // Status banner overlay on top of map with AnimatedContent
                AnimatedContent(
                    targetState = trip.status,
                    transitionSpec = {
                        (slideInVertically { -it } + fadeIn(animationSpec = tween(400)))
                            .togetherWith(slideOutVertically { it } + fadeOut(animationSpec = tween(300)))
                    },
                    label = "status_banner_transition",
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .zIndex(5f)
                ) { currentStatus ->
                    val animatedColor by animateColorAsState(targetValue = statusColor, label = "banner_color")
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = animatedColor,
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("status_banner_overlay")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (currentStatus) {
                                TripStatus.REQUESTED, TripStatus.SEARCHING -> {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                TripStatus.DRIVER_ASSIGNED, TripStatus.DRIVER_ARRIVING -> {
                                    Icon(
                                        if (trip.categoryId == "cat_boda") Icons.Default.TwoWheeler else Icons.Default.DirectionsCar,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                TripStatus.DRIVER_ARRIVED -> {
                                    Icon(
                                        Icons.Default.Place,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                TripStatus.TRIP_IN_PROGRESS -> {
                                    Icon(
                                        Icons.Default.Navigation,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = statusTitle,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Milestone Notification Banner Overlay with spring entrance
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 58.dp, start = 16.dp, end = 16.dp)
                        .zIndex(10f)
                ) {
                    AnimatedVisibility(
                        visible = showMilestoneBanner && milestoneMessage != null,
                        enter = slideInVertically(
                            initialOffsetY = { -it },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) + fadeIn(),
                        exit = slideOutVertically(
                            targetOffsetY = { -it },
                            animationSpec = tween(300)
                        ) + fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = milestoneColor,
                            shadowElevation = 8.dp,
                            modifier = Modifier.fillMaxWidth().testTag("ride_status_milestone_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(milestoneIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (trip.status) {
                                            TripStatus.DRIVER_ASSIGNED -> "DRIVER FOUND"
                                            TripStatus.DRIVER_ARRIVING -> "DRIVER ON THE WAY"
                                            TripStatus.DRIVER_ARRIVED -> "DRIVER ARRIVED"
                                            TripStatus.TRIP_IN_PROGRESS -> "EN ROUTE"
                                            TripStatus.TRIP_COMPLETED -> "ARRIVED AT DESTINATION"
                                            else -> "STATUS UPDATE"
                                        },
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.85f),
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        text = milestoneMessage ?: "",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Persistent Floating SOS Emergency Button on the Map
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp)
                        .testTag("persistent_sos_floating_btn")
                        .clickable { showSosDialog = true },
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFFD50000),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "SOS Emergency",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "SOS EMERGENCY",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            // Bottom Driver & Trip Information Sheet
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Animated Ride Status Stepper Tracker
                    RideStatusStepper(
                        status = trip.status,
                        vehicleCategoryId = trip.categoryId
                    )

                    // Driver info header with AnimatedContent transition between Searching & Driver Assigned
                    AnimatedContent(
                        targetState = trip.driverName.isNotEmpty(),
                        transitionSpec = {
                            (expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn())
                                .togetherWith(shrinkVertically() + fadeOut())
                        },
                        label = "driver_info_transition"
                    ) { hasDriver ->
                        if (hasDriver) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Driver Avatar with vehicle badge
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = ElectricViolet,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                when (trip.categoryId) {
                                                    "cat_boda" -> Icons.Default.TwoWheeler
                                                    "cat_xl" -> Icons.Default.AirportShuttle
                                                    else -> Icons.Default.DirectionsCar
                                                },
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = trip.driverName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFFFF8E1)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(12.dp))
                                                Text(
                                                    text = "${trip.driverRating}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFF57F17)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "${trip.vehicleMakeModel} • ${trip.vehicleColor}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = trip.vehiclePlate,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = ElectricViolet.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = if (trip.categoryId == "cat_boda") "🏍️ Boda (1 Seat)" else if (trip.categoryId == "cat_xl") "🚐 6-Seater XL" else if (trip.categoryId == "cat_premium") "✨ Luxury Sedan" else "🚗 4-Seater",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp,
                                                color = ElectricViolet,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                // Call & Message Action Buttons
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${trip.driverPhone}"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(AccentEmerald.copy(alpha = 0.15f))
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Call Driver", tint = AccentEmerald, modifier = Modifier.size(18.dp))
                                    }

                                    IconButton(
                                        onClick = {
                                            showChatDialog = true
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(ElectricViolet.copy(alpha = 0.15f))
                                            .testTag("rider_open_trip_chat_btn")
                                    ) {
                                        Icon(Icons.Default.Chat, contentDescription = "Chat with Driver", tint = ElectricViolet, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        } else {
                            // Searching loader with pulse
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ElectricViolet.copy(alpha = 0.12f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = ElectricViolet, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                                        Icon(Icons.Default.Radar, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Finding verified ${trip.categoryName} drivers...", fontWeight = FontWeight.Bold)
                                    Text("Dispatching in Nairobi corridor • Estimated arrival ~ 4 mins", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Divider(color = MaterialTheme.colorScheme.surfaceVariant)

                    // Route Summary Points
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(AccentEmerald))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Pickup: ${trip.pickup.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFD50000)))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Drop-off: ${trip.destination.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Fare & Payment Method Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "Estimated Fare", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "KES ${trip.estimatedFare.toInt()}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = ElectricViolet
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                                Text(text = trip.paymentMethod.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Bottom Action Controls (Cancel Ride / Proceed)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showCancelDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD50000))
                        ) {
                            Text("Cancel Ride")
                        }

                        if (trip.status == TripStatus.TRIP_COMPLETED || trip.status == TripStatus.PAYMENT_PENDING) {
                            Button(
                                onClick = onNavigateToPayment,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                            ) {
                                Text("Pay with M-Pesa", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Cancel Ride Dialog
        if (showCancelDialog) {
            AlertDialog(
                onDismissRequest = { showCancelDialog = false },
                title = { Text("Cancel This Ride?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Please select a reason for cancellation:")
                        listOf(
                            "Driver is taking too long",
                            "Changed my destination/plans",
                            "Driver asked me to cancel",
                            "Selected wrong pickup location",
                            "Found alternative transport"
                        ).forEach { reason ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { cancelReason = reason }
                                    .padding(vertical = 4.dp)
                            ) {
                                RadioButton(selected = cancelReason == reason, onClick = { cancelReason = reason })
                                Text(text = reason, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            repository.cancelActiveTrip(cancelReason)
                            showCancelDialog = false
                            onNavigateBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD50000))
                    ) {
                        Text("Confirm Cancellation")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCancelDialog = false }) { Text("Keep Ride") }
                }
            )
        }

        // Share Trip Modal Sheet
        if (showShareSheet) {
            ModalBottomSheet(onDismissRequest = { showShareSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Share Live Trip with Family & Friends", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Anyone with this secure link can track your live location, driver details (${trip.driverName}), and vehicle registration (${trip.vehiclePlate}) in real-time.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "https://mtaaniride.co.ke/track/${trip.shareToken}",
                            modifier = Modifier.padding(14.dp),
                            fontWeight = FontWeight.Bold,
                            color = ElectricViolet,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = {
                            val shareIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "Track my MtaaniRide trip with driver ${trip.driverName} (${trip.vehiclePlate}) live: https://mtaaniride.co.ke/track/${trip.shareToken}")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Live Ride"))
                            showShareSheet = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Tracking Link", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        // SOS Emergency Dispatch Alert Modal Dialog
        if (showSosDialog) {
            val currentLat = trip.driverCurrentLat.takeIf { it != 0.0 } ?: trip.pickup.latitude
            val currentLng = trip.driverCurrentLng.takeIf { it != 0.0 } ?: trip.pickup.longitude
            val gpsCoordsFormatted = "${"%.5f".format(currentLat)}, ${"%.5f".format(currentLng)}"

            AlertDialog(
                onDismissRequest = { showSosDialog = false },
                icon = {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFFEBEE),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFD50000), modifier = Modifier.size(32.dp))
                        }
                    }
                },
                title = {
                    Text(
                        if (sosTriggeredSuccess) "🚨 Emergency SOS Dispatched" else "🚨 Confirm Emergency SOS Alert",
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFD50000),
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!sosTriggeredSuccess) {
                            Text(
                                "Pressing Send will immediately transmit your live GPS coordinates, vehicle registration (${trip.vehiclePlate}), and driver details (${trip.driverName}) to:",
                                style = MaterialTheme.typography.bodySmall
                            )

                            // Telemetry details card
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("📍 Live GPS: $gpsCoordsFormatted", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("📍 Location: ${trip.pickup.name}", fontSize = 12.sp)
                                    Text("🚖 Driver: ${trip.driverName} (${trip.vehiclePlate})", fontSize = 12.sp)
                                }
                            }

                            // Dispatched recipients
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFFEBEE),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("1. Mtaani 24/7 Safety Command Desk", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFD50000))
                                    Text("2. Emergency Contact: ${currentUser.emergencyContactName} (${currentUser.emergencyContactPhone})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFD50000))
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFE8F5E9),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("✅ Safety Alert Active", fontWeight = FontWeight.Bold, color = AccentEmerald)
                                    Text("Live GPS telemetry ($gpsCoordsFormatted) and alert broadcast have been logged to Platform Operations Desk.", fontSize = 12.sp)
                                    if (sosAlertId != null) {
                                        Text("Incident ID: $sosAlertId", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (!sosTriggeredSuccess) {
                        Button(
                            onClick = {
                                repository.triggerSosAlert(
                                    customLat = currentLat,
                                    customLng = currentLng
                                ) { alertId, _ ->
                                    sosAlertId = alertId
                                    sosTriggeredSuccess = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD50000)),
                            modifier = Modifier.testTag("confirm_sos_dispatch_btn")
                        ) {
                            Text("SEND SOS ALERT NOW", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Call 999 Police
                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:999"))
                                    context.startActivity(intent)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD50000)),
                                modifier = Modifier.testTag("call_police_btn")
                            ) {
                                Icon(Icons.Default.LocalPolice, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Call 999")
                            }

                            // Call Next of Kin
                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${currentUser.emergencyContactPhone}"))
                                    context.startActivity(intent)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                modifier = Modifier.testTag("call_emergency_contact_btn")
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Call Kin")
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showSosDialog = false
                        sosTriggeredSuccess = false
                    }) {
                        Text(if (sosTriggeredSuccess) "Close" else "Cancel")
                    }
                }
            )
        }

        // In-Trip Real-time Chat Dialog
        if (showChatDialog) {
            TripChatDialog(
                trip = trip,
                repository = repository,
                onDismiss = { showChatDialog = false }
            )
        }
    }
}

/**
 * Animated stepper tracking ride lifecycle phases:
 * 1. Dispatch (Locating nearby verified driver)
 * 2. Driver (Driver assigned & driving towards rider)
 * 3. Arrived (Driver waiting at pickup)
 * 4. Trip (En route to destination)
 */
@Composable
fun RideStatusStepper(
    status: TripStatus,
    vehicleCategoryId: String,
    modifier: Modifier = Modifier
) {
    val stepIndex = when (status) {
        TripStatus.REQUESTED, TripStatus.SEARCHING -> 0
        TripStatus.DRIVER_ASSIGNED, TripStatus.DRIVER_ARRIVING -> 1
        TripStatus.DRIVER_ARRIVED -> 2
        TripStatus.TRIP_IN_PROGRESS, TripStatus.TRIP_COMPLETED, TripStatus.PAYMENT_PENDING, TripStatus.PAYMENT_COMPLETED -> 3
        else -> 0
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (stepIndex.toFloat() / 3f).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "stepper_progress"
    )

    val vehicleIcon = when (vehicleCategoryId) {
        "cat_boda" -> Icons.Default.TwoWheeler
        "cat_xl" -> Icons.Default.AirportShuttle
        else -> Icons.Default.DirectionsCar
    }

    val stepLabels = listOf("Dispatch", "Driver", "Arrived", "Trip")
    val stepIcons = listOf(
        Icons.Default.Radar,
        vehicleIcon,
        Icons.Default.Place,
        Icons.Default.Flag
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            // Background track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            // Animated progress track
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ElectricViolet)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Step Nodes Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            stepLabels.forEachIndexed { index, label ->
                val isCompleted = index < stepIndex
                val isCurrent = index == stepIndex
                val nodeColor by animateColorAsState(
                    targetValue = when {
                        isCurrent -> ElectricViolet
                        isCompleted -> AccentEmerald
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    animationSpec = tween(400),
                    label = "node_color_$index"
                )
                val iconTint by animateColorAsState(
                    targetValue = when {
                        isCurrent || isCompleted -> Color.White
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(400),
                    label = "icon_tint_$index"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(68.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = nodeColor,
                        shadowElevation = if (isCurrent) 4.dp else 0.dp,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isCompleted) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(stepIcons[index], contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isCurrent) ElectricViolet else if (isCompleted) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

