package com.example.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.view.animation.LinearInterpolator
import androidx.compose.animation.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.model.LocationPoint
import com.example.core.model.TripStatus
import com.example.data.repository.NairobiGeospatialEngine
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.*
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Google Maps SDK integration for real-time live navigation.
 * Displays animated driver vehicle tracking with realistic vehicle-specific icons (4-seater car, bike, 6-seater),
 * calculates and renders real-time route between rider and driver, and updates destination routes after pickup.
 */
@Composable
fun MtaaniGoogleMapView(
    riderLocation: LocationPoint?,
    driverLat: Double,
    driverLng: Double,
    destination: LocationPoint? = null,
    driverHeading: Float = 0f,
    vehicleCategoryId: String = "cat_economy",
    vehicleCapacity: Int = 4,
    tripStatus: TripStatus? = null,
    modifier: Modifier = Modifier,
    mapType: Int = GoogleMap.MAP_TYPE_NORMAL,
    onMapReady: (GoogleMap) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    var googleMapInstance by remember { mutableStateOf<GoogleMap?>(null) }
    var mapLoadFailed by remember { mutableStateOf(false) }

    // Navigation controller that holds animated markers and polyline across updates
    val mapController = remember { GoogleMapLiveTrackingController(context) }

    // MapView instance remembered with lifecycle
    val mapView = remember {
        MapView(context).apply {
            onCreate(Bundle())
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(Bundle())
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            try {
                mapController.cleanup()
                mapView.onDestroy()
            } catch (e: Exception) {
                // Ignore cleanup errors
            }
        }
    }

    // Real-time distance and ETA calculations based on ride phase
    val navigationInfo by remember(driverLat, driverLng, tripStatus, riderLocation, destination) {
        derivedStateOf {
            calculateTripNavigationStats(
                driverLat = driverLat,
                driverLng = driverLng,
                riderLocation = riderLocation,
                destination = destination,
                tripStatus = tripStatus
            )
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(16.dp)).testTag("google_maps_container")) {
        if (!mapLoadFailed) {
            AndroidView(
                factory = {
                    mapView.apply {
                        getMapAsync { map ->
                            try {
                                googleMapInstance = map
                                map.mapType = mapType
                                map.uiSettings.isZoomControlsEnabled = false
                                map.uiSettings.isCompassEnabled = true
                                map.uiSettings.isMyLocationButtonEnabled = false

                                mapController.attachMap(map)
                                mapController.updateState(
                                    rider = riderLocation,
                                    driverLat = driverLat,
                                    driverLng = driverLng,
                                    destination = destination,
                                    driverHeading = driverHeading,
                                    vehicleCategoryId = vehicleCategoryId,
                                    vehicleCapacity = vehicleCapacity,
                                    tripStatus = tripStatus,
                                    animateMovement = false
                                )
                                onMapReady(map)
                            } catch (e: Exception) {
                                mapLoadFailed = true
                            }
                        }
                    }
                },
                update = {
                    googleMapInstance?.let { map ->
                        try {
                            map.mapType = mapType
                            mapController.updateState(
                                rider = riderLocation,
                                driverLat = driverLat,
                                driverLng = driverLng,
                                destination = destination,
                                driverHeading = driverHeading,
                                vehicleCategoryId = vehicleCategoryId,
                                vehicleCapacity = vehicleCapacity,
                                tripStatus = tripStatus,
                                animateMovement = true
                            )
                        } catch (e: Exception) {
                            // Non-fatal map update exception
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // High-fidelity fallback view if Google Play Services is unavailable
            InteractiveNairobiMap(
                pickup = riderLocation,
                destination = destination,
                driverLat = driverLat,
                driverLng = driverLng,
                isDriverMoving = true,
                vehicleCategoryId = vehicleCategoryId,
                vehicleCapacity = vehicleCapacity,
                statusText = "Live GPS Track • Driver: ${"%.4f".format(driverLat)}, ${"%.4f".format(driverLng)}",
                modifier = Modifier.fillMaxSize()
            )
        }

        // Live Real-time Turn-by-Turn & Route HUD Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .shadow(4.dp, RoundedCornerShape(12.dp))
                .testTag("map_navigation_telemetry_hud")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(AccentEmerald)
                    )
                    Text(
                        text = navigationInfo.stageTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ElectricViolet
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (vehicleCategoryId == "cat_boda") Icons.Default.TwoWheeler else Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${navigationInfo.distanceText} • ETA ${navigationInfo.etaText}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = navigationInfo.vehicleDescription,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Re-center floating button
        FloatingActionButton(
            onClick = {
                googleMapInstance?.let { map ->
                    mapController.recenterMap(map, riderLocation, driverLat, driverLng, destination, tripStatus)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .size(44.dp)
                .testTag("map_recenter_fab"),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = ElectricViolet
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = "Center Map", modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * Data holder for real-time navigation telemetry HUD
 */
data class NavigationStats(
    val stageTitle: String,
    val distanceText: String,
    val etaText: String,
    val vehicleDescription: String
)

private fun calculateTripNavigationStats(
    driverLat: Double,
    driverLng: Double,
    riderLocation: LocationPoint?,
    destination: LocationPoint?,
    tripStatus: TripStatus?
): NavigationStats {
    val isAfterPickup = tripStatus == TripStatus.TRIP_IN_PROGRESS ||
            tripStatus == TripStatus.TRIP_COMPLETED ||
            tripStatus == TripStatus.PAYMENT_PENDING ||
            tripStatus == TripStatus.PAYMENT_COMPLETED

    val targetPoint = if (isAfterPickup) destination else riderLocation

    val distanceKm = if (targetPoint != null) {
        NairobiGeospatialEngine.calculateStraightDistanceKm(
            driverLat,
            driverLng,
            targetPoint.latitude,
            targetPoint.longitude
        )
    } else {
        1.2
    }

    val etaMinutes = (distanceKm * 2.8).coerceAtLeast(1.0).toInt()

    val stage = when {
        tripStatus == TripStatus.REQUESTED || tripStatus == TripStatus.SEARCHING -> "Finding Nearest Driver"
        tripStatus == TripStatus.DRIVER_ASSIGNED || tripStatus == TripStatus.DRIVER_ARRIVING -> "Driver En Route to Pickup"
        tripStatus == TripStatus.DRIVER_ARRIVED -> "Driver Waiting at Pickup Pin"
        tripStatus == TripStatus.TRIP_IN_PROGRESS -> "En Route to Destination"
        isAfterPickup -> "Arrived at Destination"
        else -> "Google Maps Live Telemetry"
    }

    return NavigationStats(
        stageTitle = stage,
        distanceText = "${String.format(java.util.Locale.US, "%.1f", distanceKm)} km",
        etaText = "$etaMinutes mins",
        vehicleDescription = if (isAfterPickup) "Tracking to ${destination?.name ?: "Destination"}" else "Tracking to ${riderLocation?.name ?: "Pickup"}"
    )
}

/**
 * Controller that manages Google Maps markers and smoothly animates driver position updates
 */
class GoogleMapLiveTrackingController(private val context: Context) {
    private var map: GoogleMap? = null
    private var driverMarker: Marker? = null
    private var riderMarker: Marker? = null
    private var destinationMarker: Marker? = null
    private var routePolyline: Polyline? = null

    private var currentPositionAnimator: ValueAnimator? = null
    private var lastDriverPosition: LatLng? = null
    private var currentVehicleCategory: String? = null
    private var currentVehicleCapacity: Int = 4
    private var lastTripStatus: TripStatus? = null

    fun attachMap(googleMap: GoogleMap) {
        this.map = googleMap
    }

    fun updateState(
        rider: LocationPoint?,
        driverLat: Double,
        driverLng: Double,
        destination: LocationPoint?,
        driverHeading: Float,
        vehicleCategoryId: String,
        vehicleCapacity: Int,
        tripStatus: TripStatus?,
        animateMovement: Boolean
    ) {
        val currentMap = map ?: return
        val newDriverPos = LatLng(driverLat, driverLng)

        // 1. Rider Marker (Pickup)
        if (rider != null) {
            val riderPos = LatLng(rider.latitude, rider.longitude)
            if (riderMarker == null) {
                val initial = rider.name.trim().take(1).ifBlank { "R" }
                riderMarker = currentMap.addMarker(
                    MarkerOptions()
                        .position(riderPos)
                        .title("Pickup: ${rider.name}")
                        .snippet(rider.address)
                        .anchor(0.5f, 0.95f)
                        .icon(MtaaniMapMarkerFactory.createRiderAvatarMarker(context, initial, rider.name))
                )
            } else {
                riderMarker?.position = riderPos
            }
        } else {
            riderMarker?.remove()
            riderMarker = null
        }

        // 2. Destination Marker (Drop-off)
        if (destination != null) {
            val destPos = LatLng(destination.latitude, destination.longitude)
            if (destinationMarker == null) {
                destinationMarker = currentMap.addMarker(
                    MarkerOptions()
                        .position(destPos)
                        .title("Destination: ${destination.name}")
                        .snippet(destination.address)
                        .anchor(0.5f, 0.95f)
                        .icon(MtaaniMapMarkerFactory.createDestinationMarker(context, destination.name))
                )
            } else {
                destinationMarker?.position = destPos
            }
        } else {
            destinationMarker?.remove()
            destinationMarker = null
        }

        // 3. Driver Vehicle Marker with Realistic Custom Vehicle Graphic
        val categoryChanged = currentVehicleCategory != vehicleCategoryId || currentVehicleCapacity != vehicleCapacity
        if (driverMarker == null || categoryChanged) {
            driverMarker?.remove()
            val vehicleMarkerIcon = MtaaniMapMarkerFactory.createDriverVehicleMarker(
                context = context,
                categoryId = vehicleCategoryId,
                capacity = vehicleCapacity
            )
            driverMarker = currentMap.addMarker(
                MarkerOptions()
                    .position(newDriverPos)
                    .title(if (vehicleCategoryId == "cat_boda") "Mtaani Boda Boda" else "Mtaani $vehicleCapacity-Seater Vehicle")
                    .snippet("Live Telemetry Tracking")
                    .rotation(driverHeading)
                    .anchor(0.5f, 0.5f)
                    .flat(true)
                    .icon(vehicleMarkerIcon)
            )
            currentVehicleCategory = vehicleCategoryId
            currentVehicleCapacity = vehicleCapacity
            lastDriverPosition = newDriverPos
        } else {
            val oldPos = lastDriverPosition ?: driverMarker?.position ?: newDriverPos
            val posChanged = oldPos.latitude != newDriverPos.latitude || oldPos.longitude != newDriverPos.longitude

            if (posChanged) {
                val computedBearing = calculateBearing(oldPos, newDriverPos)
                val targetHeading = if (driverHeading != 0f) driverHeading else computedBearing

                if (animateMovement) {
                    animateDriverMovement(oldPos, newDriverPos, targetHeading)
                } else {
                    driverMarker?.position = newDriverPos
                    driverMarker?.rotation = targetHeading
                }
                lastDriverPosition = newDriverPos
            }
        }

        // 4. Real-time Route Calculation between Driver, Rider, and Destination
        updateRoutePolyline(
            currentMap = currentMap,
            driverPos = newDriverPos,
            rider = rider,
            destination = destination,
            tripStatus = tripStatus
        )

        // Initial camera center if first load or status changed
        if (lastTripStatus != tripStatus) {
            recenterMap(currentMap, rider, driverLat, driverLng, destination, tripStatus)
            lastTripStatus = tripStatus
        }
    }

    /**
     * Smoothly animates driver marker position and bearing from oldPos to newPos
     */
    private fun animateDriverMovement(startPos: LatLng, endPos: LatLng, targetBearing: Float) {
        currentPositionAnimator?.cancel()

        val startRotation = driverMarker?.rotation ?: 0f
        // Calculate shortest angular rotation
        val rotDiff = ((targetBearing - startRotation + 540) % 360) - 180

        currentPositionAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            interpolator = LinearInterpolator()
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                val lat = startPos.latitude + (endPos.latitude - startPos.latitude) * fraction
                val lng = startPos.longitude + (endPos.longitude - startPos.longitude) * fraction
                val rot = startRotation + rotDiff * fraction

                val currentAnimatedPos = LatLng(lat, lng)
                driverMarker?.position = currentAnimatedPos
                driverMarker?.rotation = rot
            }
            start()
        }
    }

    /**
     * Calculates and renders the road route polyline:
     * - Before pickup: Route between Driver and Rider's location
     * - After pickup: Route between Driver (Rider in vehicle) and Destination
     */
    private fun updateRoutePolyline(
        currentMap: GoogleMap,
        driverPos: LatLng,
        rider: LocationPoint?,
        destination: LocationPoint?,
        tripStatus: TripStatus?
    ) {
        val isAfterPickup = tripStatus == TripStatus.TRIP_IN_PROGRESS ||
                tripStatus == TripStatus.TRIP_COMPLETED ||
                tripStatus == TripStatus.PAYMENT_PENDING ||
                tripStatus == TripStatus.PAYMENT_COMPLETED

        val routePoints = mutableListOf<LatLng>()

        if (!isAfterPickup && rider != null) {
            // Stage 1: Route from Driver's real-time position to Rider pickup
            val driverPoint = LocationPoint("Driver", "Road", driverPos.latitude, driverPos.longitude)
            val waypoints = NairobiGeospatialEngine.generateRouteWaypoints(driverPoint, rider, stepsCount = 10)
            routePoints.addAll(waypoints.map { LatLng(it.latitude, it.longitude) })
        } else if (isAfterPickup && destination != null) {
            // Stage 2: Route from Driver's real-time position (with Rider) to Destination
            val driverPoint = LocationPoint("Driver", "Road", driverPos.latitude, driverPos.longitude)
            val waypoints = NairobiGeospatialEngine.generateRouteWaypoints(driverPoint, destination, stepsCount = 12)
            routePoints.addAll(waypoints.map { LatLng(it.latitude, it.longitude) })
        } else {
            // Fallback overview route
            routePoints.add(driverPos)
            rider?.let { routePoints.add(LatLng(it.latitude, it.longitude)) }
            destination?.let { routePoints.add(LatLng(it.latitude, it.longitude)) }
        }

        if (routePoints.size >= 2) {
            if (routePolyline == null) {
                routePolyline = currentMap.addPolyline(
                    PolylineOptions()
                        .addAll(routePoints)
                        .width(14f)
                        .color(android.graphics.Color.parseColor("#6200EA"))
                        .jointType(JointType.ROUND)
                        .startCap(RoundCap())
                        .endCap(RoundCap())
                        .geodesic(true)
                )
            } else {
                routePolyline?.points = routePoints
            }
        }
    }

    fun recenterMap(
        currentMap: GoogleMap,
        rider: LocationPoint?,
        driverLat: Double,
        driverLng: Double,
        destination: LocationPoint?,
        tripStatus: TripStatus?
    ) {
        val boundsBuilder = LatLngBounds.Builder()
        val driverPos = LatLng(driverLat, driverLng)
        boundsBuilder.include(driverPos)
        var count = 1

        val isAfterPickup = tripStatus == TripStatus.TRIP_IN_PROGRESS ||
                tripStatus == TripStatus.TRIP_COMPLETED ||
                tripStatus == TripStatus.PAYMENT_PENDING ||
                tripStatus == TripStatus.PAYMENT_COMPLETED

        if (!isAfterPickup && rider != null) {
            boundsBuilder.include(LatLng(rider.latitude, rider.longitude))
            count++
        } else if (isAfterPickup && destination != null) {
            boundsBuilder.include(LatLng(destination.latitude, destination.longitude))
            count++
        } else {
            rider?.let {
                boundsBuilder.include(LatLng(it.latitude, it.longitude))
                count++
            }
            destination?.let {
                boundsBuilder.include(LatLng(it.latitude, it.longitude))
                count++
            }
        }

        try {
            if (count > 1) {
                val bounds = boundsBuilder.build()
                currentMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 130))
            } else {
                currentMap.animateCamera(CameraUpdateFactory.newLatLngZoom(driverPos, 15f))
            }
        } catch (e: Exception) {
            currentMap.moveCamera(CameraUpdateFactory.newLatLngZoom(driverPos, 14f))
        }
    }

    fun cleanup() {
        currentPositionAnimator?.cancel()
        driverMarker?.remove()
        riderMarker?.remove()
        destinationMarker?.remove()
        routePolyline?.remove()
        driverMarker = null
        riderMarker = null
        destinationMarker = null
        routePolyline = null
        lastDriverPosition = null
    }

    private fun calculateBearing(start: LatLng, end: LatLng): Float {
        val startLat = Math.toRadians(start.latitude)
        val startLng = Math.toRadians(start.longitude)
        val endLat = Math.toRadians(end.latitude)
        val endLng = Math.toRadians(end.longitude)

        val dLng = endLng - startLng
        val y = sin(dLng) * cos(endLat)
        val x = cos(startLat) * sin(endLat) - sin(startLat) * cos(endLat) * cos(dLng)
        val bearing = Math.toDegrees(atan2(y, x))
        return ((bearing + 360) % 360).toFloat()
    }
}

/**
 * Factory for creating rich, realistic custom Google Maps markers:
 * - 4-Seater Car: 4 visible passenger/driver seats, 4 external rubber wheels, headlights, taillights, windshield.
 * - Bike / Motorcycle: Top-down motorcycle with front wheel, handlebars & rubber grips, fuel tank, helmeted rider, saddle, rear wheel.
 * - 6-Seater Van: MPV chassis with 3 rows of 2 seats (6 seats), roof rails, panoramic glass.
 * - Executive / Luxury: Obsidian metallic sedan with gold accents and luxury bucket seats.
 */
object MtaaniMapMarkerFactory {

    fun createDriverVehicleMarker(
        context: Context,
        categoryId: String? = null,
        capacity: Int = 4
    ): BitmapDescriptor {
        return try {
            when {
                categoryId == "cat_boda" || capacity <= 2 -> createMotorcycleMarker()
                categoryId == "cat_xl" || capacity >= 6 -> createSixSeaterVanMarker()
                categoryId == "cat_premium" -> createLuxurySedanMarker()
                else -> createFourSeaterCarMarker()
            }
        } catch (e: Exception) {
            BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET)
        }
    }

    /**
     * Realistic Motorcycle / Boda Boda top-down marker
     */
    private fun createMotorcycleMarker(): BitmapDescriptor {
        val width = 130
        val height = 140
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Drop shadow under motorcycle
        paint.color = android.graphics.Color.argb(70, 0, 0, 0)
        canvas.drawOval(RectF(48f, 26f, 82f, 126f), paint)

        // 2. Yellow forward headlight beam
        val headlightBeam = Path().apply {
            moveTo(65f, 24f)
            lineTo(38f, 2f)
            lineTo(92f, 2f)
            close()
        }
        paint.color = android.graphics.Color.argb(90, 255, 235, 59)
        canvas.drawPath(headlightBeam, paint)

        // 3. Front wheel (black tire with silver spoke hub)
        paint.color = android.graphics.Color.parseColor("#212121")
        canvas.drawRoundRect(RectF(61f, 18f, 69f, 44f), 4f, 4f, paint)
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawRoundRect(RectF(63f, 24f, 67f, 38f), 2f, 2f, paint)

        // 4. Handlebars extending left and right with rubber grips & chrome mirrors
        paint.color = android.graphics.Color.parseColor("#455A64")
        paint.strokeWidth = 5f
        paint.style = Paint.Style.STROKE
        canvas.drawLine(42f, 42f, 88f, 42f, paint)
        paint.style = Paint.Style.FILL

        // Left and right grips
        paint.color = android.graphics.Color.parseColor("#111111")
        canvas.drawRoundRect(RectF(38f, 39f, 44f, 45f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(86f, 39f, 92f, 45f), 2f, 2f, paint)

        // Side mirrors
        paint.color = android.graphics.Color.parseColor("#90CAF9")
        canvas.drawCircle(39f, 36f, 3.5f, paint)
        canvas.drawCircle(91f, 36f, 3.5f, paint)

        // 5. Fuel tank in Vibrant Emerald
        paint.color = android.graphics.Color.parseColor("#00C853")
        canvas.drawRoundRect(RectF(56f, 44f, 74f, 66f), 8f, 8f, paint)

        // 6. Rider's Helmet (top view, with front visor)
        paint.color = android.graphics.Color.parseColor("#FFD600") // Yellow safety helmet
        canvas.drawCircle(65f, 74f, 14f, paint)
        paint.color = android.graphics.Color.parseColor("#212121") // Dark visor
        canvas.drawRoundRect(RectF(55f, 63f, 75f, 71f), 4f, 4f, paint)

        // 7. Motorcycle Long Saddle / Seat
        paint.color = android.graphics.Color.parseColor("#263238")
        canvas.drawRoundRect(RectF(58f, 86f, 72f, 114f), 6f, 6f, paint)

        // 8. Rear wheel
        paint.color = android.graphics.Color.parseColor("#212121")
        canvas.drawRoundRect(RectF(61f, 106f, 69f, 130f), 4f, 4f, paint)

        // 9. Rear red taillight
        paint.color = android.graphics.Color.parseColor("#D50000")
        canvas.drawRoundRect(RectF(61f, 126f, 69f, 131f), 2f, 2f, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    /**
     * Realistic 4-Seater Car top-down marker with 4 distinct seats visible in the cabin
     */
    private fun createFourSeaterCarMarker(): BitmapDescriptor {
        val width = 140
        val height = 160
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Drop shadow
        paint.color = android.graphics.Color.argb(75, 0, 0, 0)
        canvas.drawRoundRect(RectF(34f, 24f, 106f, 146f), 20f, 20f, paint)

        // 2. Forward dual headlight beams
        val headlightBeam = Path().apply {
            moveTo(44f, 22f)
            lineTo(20f, 2f)
            lineTo(62f, 2f)
            close()
            moveTo(96f, 22f)
            lineTo(78f, 2f)
            lineTo(120f, 2f)
            close()
        }
        paint.color = android.graphics.Color.argb(70, 255, 235, 59)
        canvas.drawPath(headlightBeam, paint)

        // 3. 4 Rubber Wheels with silver alloy rims
        paint.color = android.graphics.Color.parseColor("#212121")
        // Front wheels
        canvas.drawRoundRect(RectF(32f, 34f, 41f, 54f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(99f, 34f, 108f, 54f), 3f, 3f, paint)
        // Rear wheels
        canvas.drawRoundRect(RectF(32f, 106f, 41f, 126f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(99f, 106f, 108f, 126f), 3f, 3f, paint)
        // Silver alloy rims
        paint.color = android.graphics.Color.parseColor("#CFD8DC")
        canvas.drawRoundRect(RectF(34f, 38f, 39f, 50f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(101f, 38f, 106f, 50f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(34f, 110f, 39f, 122f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(101f, 110f, 106f, 122f), 2f, 2f, paint)

        // 4. Car Outer Chassis in Electric Violet
        paint.color = android.graphics.Color.parseColor("#6200EA")
        canvas.drawRoundRect(RectF(38f, 22f, 102f, 142f), 18f, 18f, paint)

        // 5. Front Hood
        paint.color = android.graphics.Color.parseColor("#5300E8")
        canvas.drawRoundRect(RectF(42f, 24f, 98f, 44f), 12f, 12f, paint)

        // Xenon LED Headlights
        paint.color = android.graphics.Color.parseColor("#FFEA00")
        canvas.drawRoundRect(RectF(43f, 24f, 53f, 30f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(87f, 24f, 97f, 30f), 3f, 3f, paint)

        // 6. Front Windshield (curved glass)
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawRoundRect(RectF(43f, 46f, 97f, 60f), 6f, 6f, paint)

        // 7. Interior Cabin (Glass cut out showing 4 SEATS clearly)
        paint.color = android.graphics.Color.parseColor("#263238")
        canvas.drawRoundRect(RectF(44f, 61f, 96f, 116f), 4f, 4f, paint)

        // Center console dividing rows
        paint.color = android.graphics.Color.parseColor("#37474F")
        canvas.drawRect(68f, 62f, 72f, 115f, paint)

        // 4 CLEARLY RENDERED SEATS:
        // Seat 1: Front-left (Driver) with headrest
        paint.color = android.graphics.Color.parseColor("#ECEFF1")
        canvas.drawRoundRect(RectF(48f, 64f, 65f, 83f), 4f, 4f, paint)
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawCircle(56.5f, 67f, 3.5f, paint)

        // Seat 2: Front-right (Passenger) with headrest
        paint.color = android.graphics.Color.parseColor("#ECEFF1")
        canvas.drawRoundRect(RectF(75f, 64f, 92f, 83f), 4f, 4f, paint)
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawCircle(83.5f, 67f, 3.5f, paint)

        // Seat 3: Rear-left (Passenger) with headrest
        paint.color = android.graphics.Color.parseColor("#ECEFF1")
        canvas.drawRoundRect(RectF(48f, 92f, 65f, 111f), 4f, 4f, paint)
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawCircle(56.5f, 95f, 3.5f, paint)

        // Seat 4: Rear-right (Passenger) with headrest
        paint.color = android.graphics.Color.parseColor("#ECEFF1")
        canvas.drawRoundRect(RectF(75f, 92f, 92f, 111f), 4f, 4f, paint)
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawCircle(83.5f, 95f, 3.5f, paint)

        // 8. Side mirrors
        paint.color = android.graphics.Color.parseColor("#6200EA")
        canvas.drawRoundRect(RectF(33f, 52f, 38f, 60f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(102f, 52f, 107f, 60f), 2f, 2f, paint)

        // 9. Rear Window
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawRoundRect(RectF(45f, 118f, 95f, 128f), 5f, 5f, paint)

        // 10. Rear Red LED Taillights
        paint.color = android.graphics.Color.parseColor("#D50000")
        canvas.drawRoundRect(RectF(42f, 137f, 54f, 142f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(86f, 137f, 98f, 142f), 2f, 2f, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    /**
     * Realistic 6-Seater MPV / Van marker with 3 rows of 2 seats (6 seats)
     */
    private fun createSixSeaterVanMarker(): BitmapDescriptor {
        val width = 150
        val height = 180
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Drop shadow
        paint.color = android.graphics.Color.argb(75, 0, 0, 0)
        canvas.drawRoundRect(RectF(36f, 22f, 114f, 168f), 22f, 22f, paint)

        // 2. Headlight beam
        val headlightBeam = Path().apply {
            moveTo(48f, 20f)
            lineTo(22f, 2f)
            lineTo(72f, 2f)
            close()
            moveTo(102f, 20f)
            lineTo(78f, 2f)
            lineTo(128f, 2f)
            close()
        }
        paint.color = android.graphics.Color.argb(70, 255, 235, 59)
        canvas.drawPath(headlightBeam, paint)

        // 3. Wheels
        paint.color = android.graphics.Color.parseColor("#212121")
        canvas.drawRoundRect(RectF(32f, 36f, 42f, 58f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(108f, 36f, 118f, 58f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(32f, 126f, 42f, 148f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(108f, 126f, 118f, 148f), 3f, 3f, paint)

        // 4. Van Body (Dark Sapphire Blue)
        paint.color = android.graphics.Color.parseColor("#1565C0")
        canvas.drawRoundRect(RectF(40f, 20f, 110f, 164f), 18f, 18f, paint)

        // Headlights
        paint.color = android.graphics.Color.parseColor("#FFEA00")
        canvas.drawRoundRect(RectF(44f, 22f, 56f, 28f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(94f, 22f, 106f, 28f), 3f, 3f, paint)

        // Front Windshield
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawRoundRect(RectF(44f, 44f, 106f, 58f), 5f, 5f, paint)

        // Interior Cabin
        paint.color = android.graphics.Color.parseColor("#263238")
        canvas.drawRoundRect(RectF(45f, 60f, 105f, 140f), 4f, 4f, paint)

        // Center aisle
        paint.color = android.graphics.Color.parseColor("#37474F")
        canvas.drawRect(72f, 60f, 78f, 140f, paint)

        // 6 SEATS IN 3 ROWS OF 2:
        // Row 1 (Seats 1 & 2):
        paint.color = android.graphics.Color.parseColor("#ECEFF1")
        canvas.drawRoundRect(RectF(48f, 63f, 68f, 82f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(82f, 63f, 102f, 82f), 3f, 3f, paint)
        paint.color = android.graphics.Color.parseColor("#90A4AE")
        canvas.drawCircle(58f, 66f, 3f, paint)
        canvas.drawCircle(92f, 66f, 3f, paint)

        // Row 2 (Seats 3 & 4):
        paint.color = android.graphics.Color.parseColor("#ECEFF1")
        canvas.drawRoundRect(RectF(48f, 88f, 68f, 107f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(82f, 88f, 102f, 107f), 3f, 3f, paint)
        paint.color = android.graphics.Color.parseColor("#90A4AE")
        canvas.drawCircle(58f, 91f, 3f, paint)
        canvas.drawCircle(92f, 91f, 3f, paint)

        // Row 3 (Seats 5 & 6):
        paint.color = android.graphics.Color.parseColor("#ECEFF1")
        canvas.drawRoundRect(RectF(48f, 113f, 68f, 132f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(82f, 113f, 102f, 132f), 3f, 3f, paint)
        paint.color = android.graphics.Color.parseColor("#90A4AE")
        canvas.drawCircle(58f, 116f, 3f, paint)
        canvas.drawCircle(92f, 116f, 3f, paint)

        // Roof rails
        paint.color = android.graphics.Color.parseColor("#90CAF9")
        paint.strokeWidth = 3f
        paint.style = Paint.Style.STROKE
        canvas.drawLine(44f, 48f, 44f, 142f, paint)
        canvas.drawLine(106f, 48f, 106f, 142f, paint)
        paint.style = Paint.Style.FILL

        // Rear window & Taillights
        paint.color = android.graphics.Color.parseColor("#B0BEC5")
        canvas.drawRoundRect(RectF(47f, 143f, 103f, 152f), 4f, 4f, paint)
        paint.color = android.graphics.Color.parseColor("#D50000")
        canvas.drawRoundRect(RectF(44f, 158f, 56f, 164f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(94f, 158f, 106f, 164f), 2f, 2f, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    /**
     * Luxury / Executive Sedan marker
     */
    private fun createLuxurySedanMarker(): BitmapDescriptor {
        val width = 140
        val height = 160
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Drop shadow
        paint.color = android.graphics.Color.argb(80, 0, 0, 0)
        canvas.drawRoundRect(RectF(34f, 24f, 106f, 146f), 20f, 20f, paint)

        // Wheels
        paint.color = android.graphics.Color.parseColor("#212121")
        canvas.drawRoundRect(RectF(32f, 34f, 41f, 54f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(99f, 34f, 108f, 54f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(32f, 106f, 41f, 126f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(99f, 106f, 108f, 126f), 3f, 3f, paint)

        // Obsidian Metallic Chassis
        paint.color = android.graphics.Color.parseColor("#1A237E")
        canvas.drawRoundRect(RectF(38f, 22f, 102f, 142f), 18f, 18f, paint)

        // Luxury Gold Coachline accents along edges
        paint.color = android.graphics.Color.parseColor("#FFD700")
        paint.strokeWidth = 2f
        paint.style = Paint.Style.STROKE
        canvas.drawRoundRect(RectF(40f, 24f, 100f, 140f), 16f, 16f, paint)
        paint.style = Paint.Style.FILL

        // Headlights
        paint.color = android.graphics.Color.parseColor("#FFEA00")
        canvas.drawRoundRect(RectF(43f, 24f, 53f, 30f), 3f, 3f, paint)
        canvas.drawRoundRect(RectF(87f, 24f, 97f, 30f), 3f, 3f, paint)

        // Tinted Panoramic Glass Roof
        paint.color = android.graphics.Color.parseColor("#37474F")
        canvas.drawRoundRect(RectF(44f, 48f, 96f, 120f), 6f, 6f, paint)

        // 4 Luxury Leather Bucket Seats in Tan
        paint.color = android.graphics.Color.parseColor("#D7CCC8")
        canvas.drawRoundRect(RectF(48f, 64f, 65f, 83f), 4f, 4f, paint)
        canvas.drawRoundRect(RectF(75f, 64f, 92f, 83f), 4f, 4f, paint)
        canvas.drawRoundRect(RectF(48f, 92f, 65f, 111f), 4f, 4f, paint)
        canvas.drawRoundRect(RectF(75f, 92f, 92f, 111f), 4f, 4f, paint)

        // Taillights
        paint.color = android.graphics.Color.parseColor("#D50000")
        canvas.drawRoundRect(RectF(42f, 137f, 54f, 142f), 2f, 2f, paint)
        canvas.drawRoundRect(RectF(86f, 137f, 98f, 142f), 2f, 2f, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    fun createRiderAvatarMarker(context: Context, initial: String, riderName: String): BitmapDescriptor {
        return try {
            val width = 130
            val height = 150
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Shadow under pin stem
            paint.color = android.graphics.Color.argb(80, 0, 0, 0)
            canvas.drawOval(RectF(48f, 138f, 82f, 148f), paint)

            // Pin pointer stem
            paint.color = android.graphics.Color.parseColor("#00C853") // Emerald Green
            val pinPath = Path().apply {
                moveTo(65f, 142f)
                lineTo(40f, 94f)
                lineTo(90f, 94f)
                close()
            }
            canvas.drawPath(pinPath, paint)

            // Pin Head Circle
            paint.color = android.graphics.Color.parseColor("#00C853")
            canvas.drawCircle(65f, 62f, 46f, paint)

            // White border
            paint.color = android.graphics.Color.WHITE
            canvas.drawCircle(65f, 62f, 40f, paint)

            // Avatar Inner Background
            paint.color = android.graphics.Color.parseColor("#E8F5E9")
            canvas.drawCircle(65f, 62f, 36f, paint)

            // User Initial Letter
            paint.color = android.graphics.Color.parseColor("#00C853")
            paint.textSize = 34f
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(initial.take(1).uppercase(), 65f, 74f, paint)

            BitmapDescriptorFactory.fromBitmap(bitmap)
        } catch (e: Exception) {
            BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
        }
    }

    fun createDestinationMarker(context: Context, destinationName: String): BitmapDescriptor {
        return try {
            val width = 130
            val height = 150
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Shadow under pin
            paint.color = android.graphics.Color.argb(80, 0, 0, 0)
            canvas.drawOval(RectF(48f, 138f, 82f, 148f), paint)

            // Pin pointer stem
            paint.color = android.graphics.Color.parseColor("#D50000") // Crimson Red
            val pinPath = Path().apply {
                moveTo(65f, 142f)
                lineTo(40f, 94f)
                lineTo(90f, 94f)
                close()
            }
            canvas.drawPath(pinPath, paint)

            // Pin Head Circle
            paint.color = android.graphics.Color.parseColor("#D50000")
            canvas.drawCircle(65f, 62f, 46f, paint)

            // White border
            paint.color = android.graphics.Color.WHITE
            canvas.drawCircle(65f, 62f, 40f, paint)

            // Inner Fill
            paint.color = android.graphics.Color.parseColor("#FFEBEE")
            canvas.drawCircle(65f, 62f, 36f, paint)

            // Finish flag icon
            paint.color = android.graphics.Color.parseColor("#D50000")
            paint.textSize = 28f
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("🏁", 65f, 72f, paint)

            BitmapDescriptorFactory.fromBitmap(bitmap)
        } catch (e: Exception) {
            BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
        }
    }
}

