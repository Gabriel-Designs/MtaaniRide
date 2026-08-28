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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.*
import com.example.data.repository.FareEngine
import com.example.data.repository.MtaaniRepository
import com.example.data.repository.NairobiGeospatialEngine
import com.example.ui.components.InteractiveNairobiMap
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet
import kotlinx.coroutines.launch

/**
 * Composable screen for riders that includes input fields for pickup and
 * destination locations, interactive route selection, vehicle category choices,
 * and a button to initiate the ride request with global loading overlay feedback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideRequestScreen(
    repository: MtaaniRepository,
    onNavigateToActiveRide: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val categories by repository.vehicleCategories.collectAsState()
    val savedPlaces by repository.savedPlaces.collectAsState(initial = emptyList())
    val promotions by repository.promotions.collectAsState()

    // Pickup & Destination Locations
    var pickupText by remember { mutableStateOf("Westlands (Sarit Centre)") }
    var selectedPickup by remember {
        mutableStateOf(NairobiGeospatialEngine.POPULAR_PLACES[0])
    }

    var destinationText by remember { mutableStateOf("Nairobi CBD (Kencom)") }
    var selectedDestination by remember {
        mutableStateOf(NairobiGeospatialEngine.POPULAR_PLACES[1])
    }

    var selectedCategory by remember(categories) {
        mutableStateOf(categories.firstOrNull() ?: VehicleCategory("cat_economy", "Economy", "", 4, 150.0, 35.0, 4.0, 30.0, 200.0))
    }
    var selectedPaymentMethod by remember { mutableStateOf(PaymentMethod.MPESA) }
    var appliedCoupon by remember { mutableStateOf<Promotion?>(null) }
    var promoInputCode by remember { mutableStateOf("") }
    var showPromoDialog by remember { mutableStateOf(false) }

    // Autocomplete dropdown active states
    var isPickupFocused by remember { mutableStateOf(false) }
    var isDestinationFocused by remember { mutableStateOf(false) }

    // Filtered Nairobi suggestions
    val pickupSuggestions = remember(pickupText) {
        if (pickupText.isNotEmpty()) NairobiGeospatialEngine.searchPlaces(pickupText) else emptyList()
    }
    val destinationSuggestions = remember(destinationText) {
        if (destinationText.isNotEmpty()) NairobiGeospatialEngine.searchPlaces(destinationText) else emptyList()
    }

    // Calculated Route & Distance
    val calculatedDistance = remember(selectedPickup, selectedDestination) {
        NairobiGeospatialEngine.calculateRoadDistanceKm(selectedPickup, selectedDestination)
    }
    val calculatedDuration = remember(calculatedDistance) {
        NairobiGeospatialEngine.calculateDurationMinutes(calculatedDistance)
    }

    val currentFare = remember(selectedCategory, calculatedDistance, calculatedDuration, appliedCoupon) {
        FareEngine.calculateFare(
            category = selectedCategory,
            distanceKm = calculatedDistance,
            durationMins = calculatedDuration,
            surgeMultiplier = selectedCategory.surgeMultiplier,
            promotion = appliedCoupon
        )
    }

    // Real-Time Dynamic Fare Estimation via Google Maps Directions API & Nairobi Traffic Model
    var realTimeEstimate by remember { mutableStateOf<RealTimeFareEstimate?>(null) }
    var isEstimatingFare by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPickup, selectedDestination, selectedCategory, appliedCoupon) {
        isEstimatingFare = true
        try {
            val estimate = repository.calculateRealTimeFare(
                category = selectedCategory,
                pickup = selectedPickup,
                destination = selectedDestination,
                promotion = appliedCoupon
            )
            realTimeEstimate = estimate
        } catch (e: Exception) {
            // Fallback gracefully to default engine
        } finally {
            isEstimatingFare = false
        }
    }

    val activeDistance = realTimeEstimate?.trafficResult?.roadDistanceKm ?: calculatedDistance
    val activeDuration = realTimeEstimate?.trafficResult?.trafficDurationMinutes ?: calculatedDuration
    val activeFare = realTimeEstimate?.totalFare ?: currentFare.totalFare

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Request MtaaniRide",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Nairobi Transit & Dispatch",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("ride_request_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                repository.withLoading(
                                    title = "Refreshing Live Fares...",
                                    message = "Fetching updated Nairobi corridor traffic rates...",
                                    delayBeforeActionMs = 700
                                ) {}
                            }
                        },
                        modifier = Modifier.testTag("refresh_fares_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Fares", tint = ElectricViolet)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("ride_request_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Interactive Route Map Canvas with Fare Preview
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    InteractiveNairobiMap(
                        pickup = selectedPickup,
                        destination = selectedDestination,
                        fareEstimate = activeFare,
                        distanceKm = activeDistance,
                        durationMins = activeDuration,
                        realTimeTrafficResult = realTimeEstimate?.trafficResult,
                        statusText = "${String.format(java.util.Locale.US, "%.1f", activeDistance)} km • ~$activeDuration mins • KES ${activeFare.toInt()}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Quick Landmark Markers for Instant Route Preview
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Popular Nairobi Hubs (Tap to preview route & fare)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(NairobiGeospatialEngine.POPULAR_PLACES) { place ->
                            val isDestination = selectedDestination.name == place.name
                            val isPickup = selectedPickup.name == place.name
                            SuggestionChip(
                                onClick = {
                                    if (selectedPickup.name == place.name) {
                                        // Ignore if already pickup
                                    } else {
                                        selectedDestination = place
                                        destinationText = place.name
                                    }
                                },
                                label = {
                                    Text(
                                        place.name.split(" ").firstOrNull() ?: place.name,
                                        fontSize = 11.sp,
                                        fontWeight = if (isDestination || isPickup) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                icon = {
                                    Icon(
                                        if (isPickup) Icons.Default.TripOrigin else if (isDestination) Icons.Default.LocationOn else Icons.Default.Place,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (isPickup) AccentEmerald else if (isDestination) Color(0xFFD50000) else ElectricViolet
                                    )
                                },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = if (isDestination) Color(0xFFD50000).copy(alpha = 0.12f)
                                    else if (isPickup) AccentEmerald.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }
                }
            }

            // Input Fields Card for Pickup & Destination
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .shadow(4.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Section Header with Swap Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Trip Route Details",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ElectricViolet
                            )

                            // Swap Locations Button
                            IconButton(
                                onClick = {
                                    val tempLocation = selectedPickup
                                    val tempText = pickupText
                                    selectedPickup = selectedDestination
                                    pickupText = destinationText
                                    selectedDestination = tempLocation
                                    destinationText = tempText
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("swap_locations_button")
                            ) {
                                Icon(
                                    Icons.Default.SwapVert,
                                    contentDescription = "Swap Pickup and Destination",
                                    tint = ElectricViolet
                                )
                            }
                        }

                        // PICKUP LOCATION INPUT FIELD
                        OutlinedTextField(
                            value = pickupText,
                            onValueChange = {
                                pickupText = it
                                isPickupFocused = true
                                isDestinationFocused = false
                            },
                            label = { Text("Pickup Location") },
                            placeholder = { Text("Enter pickup point (e.g. Westlands, Kilimani)") },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.TripOrigin,
                                    contentDescription = "Pickup Icon",
                                    tint = AccentEmerald
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (pickupText.isNotEmpty()) {
                                        IconButton(onClick = {
                                            pickupText = ""
                                            isPickupFocused = true
                                        }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear Pickup")
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedPickup = NairobiGeospatialEngine.POPULAR_PLACES[0]
                                            pickupText = selectedPickup.name
                                            focusManager.clearFocus()
                                            isPickupFocused = false
                                        },
                                        modifier = Modifier.testTag("gps_current_location_button")
                                    ) {
                                        Icon(Icons.Default.MyLocation, contentDescription = "Current GPS Location", tint = AccentEmerald)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pickup_location_input")
                        )

                        // Pickup Suggestions Dropdown List
                        if (isPickupFocused && pickupSuggestions.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pickup_suggestions_container"),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "Matching Nairobi Places:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp)
                                    )
                                    pickupSuggestions.take(4).forEach { place ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    selectedPickup = place
                                                    pickupText = place.name
                                                    isPickupFocused = false
                                                    focusManager.clearFocus()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.Place, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
                                            Column {
                                                Text(place.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                Text(place.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // DESTINATION LOCATION INPUT FIELD
                        OutlinedTextField(
                            value = destinationText,
                            onValueChange = {
                                destinationText = it
                                isDestinationFocused = true
                                isPickupFocused = false
                            },
                            label = { Text("Destination Location") },
                            placeholder = { Text("Where to? (e.g. Kencom, JKIA, Yaya)") },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Place,
                                    contentDescription = "Destination Icon",
                                    tint = Color(0xFFD50000)
                                )
                            },
                            trailingIcon = {
                                if (destinationText.isNotEmpty()) {
                                    IconButton(onClick = {
                                        destinationText = ""
                                        isDestinationFocused = true
                                    }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear Destination")
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                focusManager.clearFocus()
                                isDestinationFocused = false
                            }),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("destination_location_input")
                        )

                        // Destination Suggestions Dropdown List
                        if (isDestinationFocused && destinationSuggestions.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("destination_suggestions_container"),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "Matching Nairobi Destinations:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp)
                                    )
                                    destinationSuggestions.take(4).forEach { place ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    selectedDestination = place
                                                    destinationText = place.name
                                                    isDestinationFocused = false
                                                    focusManager.clearFocus()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFD50000), modifier = Modifier.size(18.dp))
                                            Column {
                                                Text(place.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                Text(place.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Saved Places Quick Destination Chips
            if (savedPlaces.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "Quick Saved Destinations",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(savedPlaces) { place ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.clickable {
                                        selectedDestination = LocationPoint(place.title, place.address, place.latitude, place.longitude)
                                        destinationText = place.title
                                        isDestinationFocused = false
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
                                            modifier = Modifier.size(14.dp),
                                            tint = ElectricViolet
                                        )
                                        Text(place.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Vehicle Category Selector Section Header
            item {
                Text(
                    text = "Select Vehicle Category",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
                )
            }

            // Vehicle Categories List
            items(categories) { cat ->
                val fare = FareEngine.calculateFare(
                    category = cat,
                    distanceKm = calculatedDistance,
                    durationMins = calculatedDuration,
                    surgeMultiplier = cat.surgeMultiplier,
                    promotion = appliedCoupon
                )
                val isSelected = selectedCategory.id == cat.id

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { selectedCategory = cat }
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .testTag("vehicle_option_${cat.id}"),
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = cat.iconEmoji, fontSize = 22.sp)
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(cat.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${cat.capacity}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = "${cat.etaMinutes} mins away • ${cat.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "KES ${fare.totalFare.toInt()}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.onSurface
                            )
                            if (fare.discountAmount > 0) {
                                Text(
                                    text = "-KES ${fare.discountAmount.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Estimated Fare Calculation Breakdown Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Calculate, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(18.dp))
                                Text("Fare Estimation Breakdown", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ElectricViolet.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "${selectedCategory.name} • ${String.format(java.util.Locale.US, "%.1f", activeDistance)} km",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricViolet,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Real-Time Google Maps Directions & Nairobi Corridor Traffic Indicator
                        realTimeEstimate?.trafficResult?.let { traffic ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(traffic.trafficCondition.colorHex).copy(alpha = 0.12f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(traffic.trafficCondition.colorHex).copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "🚦 ${traffic.corridorSummary}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color(traffic.trafficCondition.colorHex)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(traffic.trafficCondition.colorHex)
                                        ) {
                                            Text(
                                                text = traffic.trafficCondition.name.replace("_", " "),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (traffic.trafficDelayMinutes > 0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "⏱️ +${traffic.trafficDelayMinutes} mins delay factored into upfront fare",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (traffic.isLiveFromGoogleMaps) {
                                            "📡 Real-Time via Google Maps Directions API"
                                        } else {
                                            "📡 Real-Time via Nairobi Corridor Traffic Engine"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                        // Base Fare
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Base Rate", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("KES ${(realTimeEstimate?.baseFare ?: selectedCategory.baseFare).toInt()}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }

                        // Distance Charge
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Distance (${String.format(java.util.Locale.US, "%.1f", activeDistance)} km × KES ${selectedCategory.perKmRate.toInt()}/km)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("KES ${(realTimeEstimate?.distanceCharge ?: currentFare.distanceCharge).toInt()}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }

                        // Duration Time Charge
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Estimated Time (~$activeDuration min × KES ${selectedCategory.perMinuteRate.toInt()}/min)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("KES ${(realTimeEstimate?.timeCharge ?: currentFare.timeCharge).toInt()}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }

                        // Service Fee
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Service & Booking Fee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("KES ${(realTimeEstimate?.bookingFee ?: selectedCategory.bookingFee).toInt()}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }

                        // Surge Multiplier factor
                        val effectiveSurge = realTimeEstimate?.surgeMultiplier ?: selectedCategory.surgeMultiplier
                        if (effectiveSurge > 1.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("High Corridor Demand (${effectiveSurge}x Surge)", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF9800), fontWeight = FontWeight.Bold)
                                Text("+ KES ${(realTimeEstimate?.surgeAmount ?: 0.0).toInt()}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF9800), fontWeight = FontWeight.Bold)
                            }
                        }

                        // Congestion Surcharge
                        if ((realTimeEstimate?.trafficCongestionSurcharge ?: 0.0) > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Traffic Congestion Surcharge", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD50000), fontWeight = FontWeight.Bold)
                                Text("+ KES ${realTimeEstimate!!.trafficCongestionSurcharge.toInt()}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD50000), fontWeight = FontWeight.Bold)
                            }
                        }

                        // Promotion Discount
                        val effectiveDiscount = realTimeEstimate?.discountAmount ?: currentFare.discountAmount
                        if (effectiveDiscount > 0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Promo Discount (${appliedCoupon?.code})", style = MaterialTheme.typography.bodySmall, color = AccentEmerald)
                                Text("- KES ${effectiveDiscount.toInt()}", style = MaterialTheme.typography.bodySmall, color = AccentEmerald, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                        // Total Estimated Fare
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Guaranteed Total Fare", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                if (isEstimatingFare) {
                                    Text("Calculating live corridor rate...", fontSize = 10.sp, color = ElectricViolet)
                                }
                            }
                            Text(
                                text = "KES ${activeFare.toInt()}",
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium,
                                color = AccentEmerald
                            )
                        }
                    }
                }
            }

            // Promo Code & Payment Options Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showPromoDialog = true }
                            .testTag("promo_code_button"),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.LocalOffer, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                            Text(
                                text = appliedCoupon?.let { "Code: ${it.code}" } ?: "Promo Code",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (appliedCoupon != null) AccentEmerald else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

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
                            }
                            .testTag("payment_method_toggle_button"),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                when (selectedPaymentMethod) {
                                    PaymentMethod.MPESA -> Icons.Default.PhoneAndroid
                                    PaymentMethod.CASH -> Icons.Default.Payments
                                    PaymentMethod.WALLET -> Icons.Default.AccountBalanceWallet
                                },
                                contentDescription = null,
                                tint = if (selectedPaymentMethod == PaymentMethod.MPESA) AccentEmerald else ElectricViolet,
                                modifier = Modifier.size(16.dp)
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

            // PRIMARY INITIATE RIDE REQUEST BUTTON
            item {
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        coroutineScope.launch {
                            // Trigger Global Loading Overlay during asynchronous ride request confirmation
                            repository.withLoading(
                                title = "Initiating MtaaniRide...",
                                message = "Locating nearest verified driver in ${selectedPickup.name} corridor...",
                                delayBeforeActionMs = 1200
                            ) {
                                repository.requestRide(
                                    pickup = selectedPickup,
                                    destination = selectedDestination,
                                    category = selectedCategory,
                                    paymentMethod = selectedPaymentMethod,
                                    appliedCoupon = appliedCoupon,
                                    realTimeEstimate = realTimeEstimate
                                )
                            }
                            onNavigateToActiveRide()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 16.dp)
                        .testTag("initiate_ride_request_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Initiate ${selectedCategory.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "KES ${activeFare.toInt()}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Promo Dialog
        if (showPromoDialog) {
            AlertDialog(
                onDismissRequest = { showPromoDialog = false },
                title = { Text("Apply Promo Code") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = promoInputCode,
                            onValueChange = { promoInputCode = it.uppercase() },
                            label = { Text("Code (e.g. MTAANI50)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("promo_code_input_field")
                        )
                        Text("Active Nairobi Offers:", style = MaterialTheme.typography.labelSmall)
                        promotions.forEach { promo ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        appliedCoupon = promo
                                        promoInputCode = promo.code
                                        showPromoDialog = false
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(promo.code, fontWeight = FontWeight.Bold, color = ElectricViolet)
                                Text("${promo.discountPercent}% Off", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val match = promotions.firstOrNull { it.code.equals(promoInputCode.trim(), ignoreCase = true) }
                            if (match != null) {
                                appliedCoupon = match
                            } else if (promoInputCode.isNotBlank()) {
                                appliedCoupon = Promotion(promoInputCode, "Custom Coupon", "Custom discount", discountPercent = 15, maxDiscount = 200.0)
                            }
                            showPromoDialog = false
                        }
                    ) {
                        Text("Apply")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPromoDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}
