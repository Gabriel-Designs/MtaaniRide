package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.*
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.DarkPurple
import com.example.ui.theme.ElectricViolet
import kotlin.math.sin

@Composable
fun InteractiveNairobiMap(
    pickup: LocationPoint?,
    destination: LocationPoint?,
    driverLat: Double? = null,
    driverLng: Double? = null,
    isDriverMoving: Boolean = false,
    vehicleCategoryId: String? = "cat_economy",
    vehicleCapacity: Int = 4,
    fareEstimate: Double? = null,
    distanceKm: Double? = null,
    durationMins: Int? = null,
    showHeatmapOverlay: Boolean = false,
    demandZones: List<DemandZone> = emptyList(),
    selectedZone: DemandZone? = null,
    onZoneClick: ((DemandZone) -> Unit)? = null,
    realTimeTrafficResult: RealTimeTrafficResult? = null,
    modifier: Modifier = Modifier,
    statusText: String? = null
) {
    val textMeasurer = rememberTextMeasurer()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    // Animated pulse for pickup beacon
    val infiniteTransition = rememberInfiniteTransition(label = "map_pulse")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 12f,
        targetValue = 28f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    // Animated dash for active route traveling effect
    val routeProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "route_progress"
    )

    // Map bounds around Nairobi (Lat ~ -1.22 to -1.33, Lng ~ 36.70 to 36.93)
    val minLat = -1.335
    val maxLat = -1.220
    val minLng = 36.700
    val maxLng = 36.930

    // Zoom & pan offsets
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF14131A) else Color(0xFFE9ECF3))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.8f, 2.5f)
                    panOffset += pan
                }
            }
            .testTag("interactive_nairobi_map")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Helper to project GPS (Lat, Lng) -> Canvas (X, Y)
            fun project(lat: Double, lng: Double): Offset {
                val normalizedX = ((lng - minLng) / (maxLng - minLng)).toFloat()
                val normalizedY = ((maxLat - lat) / (maxLat - minLat)).toFloat()
                val rawX = normalizedX * width
                val rawY = normalizedY * height
                return Offset(
                    x = (rawX - width / 2) * scale + width / 2 + panOffset.x,
                    y = (rawY - height / 2) * scale + height / 2 + panOffset.y
                )
            }

            // Draw Base Nairobi Roads & Superhighways (Thika Rd, Mombasa Rd, Uhuru Hwy, Waiyaki Way, Ngong Rd)
            val roadColor = if (isDark) Color(0xFF282733) else Color(0xFFCBD2E1)
            val highwayColor = if (isDark) Color(0xFF38354A) else Color(0xFFB5BFD5)

            // Nairobi Major Highway System
            val cbdPoint = project(-1.286389, 36.817223)
            val westlandsPoint = project(-1.261899, 36.804565)
            val jkiaPoint = project(-1.321852, 36.926211)
            val kasaraniPoint = project(-1.222444, 36.892523)
            val karenPoint = project(-1.320444, 36.705523)
            val gigiriPoint = project(-1.233444, 36.816523)
            val kilimaniPoint = project(-1.293444, 36.786523)

            // Thika Superhighway (CBD -> Kasarani)
            drawLine(highwayColor, cbdPoint, kasaraniPoint, strokeWidth = 8f * scale)
            // Mombasa Road (CBD -> JKIA)
            drawLine(highwayColor, cbdPoint, jkiaPoint, strokeWidth = 9f * scale)
            // Waiyaki Way (CBD -> Westlands -> Beyond)
            drawLine(highwayColor, cbdPoint, westlandsPoint, strokeWidth = 8f * scale)
            // Ngong Road (CBD -> Kilimani -> Karen)
            drawLine(highwayColor, cbdPoint, kilimaniPoint, strokeWidth = 7f * scale)
            drawLine(highwayColor, kilimaniPoint, karenPoint, strokeWidth = 7f * scale)
            // Limuru Road (CBD -> Gigiri)
            drawLine(roadColor, cbdPoint, gigiriPoint, strokeWidth = 6f * scale)
            // Southern Bypass (Karen -> South C -> JKIA)
            val southCPoint = project(-1.318444, 36.832523)
            drawLine(roadColor, karenPoint, southCPoint, strokeWidth = 6f * scale)
            drawLine(roadColor, southCPoint, jkiaPoint, strokeWidth = 6f * scale)

            // Draw Subtle Grid/Block Roads
            for (i in 1..7) {
                val y = height * (i / 8f)
                drawLine(
                    color = roadColor.copy(alpha = 0.4f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 2f
                )
                val x = width * (i / 8f)
                drawLine(
                    color = roadColor.copy(alpha = 0.4f),
                    start = Offset(x, 0f),
                    end = Offset(x, height),
                    strokeWidth = 2f
                )
            }

            // Draw Area Landmark Labels
            val landmarkStyle = TextStyle(
                color = if (isDark) Color(0xFF8E8B9E) else Color(0xFF6B7280),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
            drawText(textMeasurer, "CBD (Kencom)", cbdPoint + Offset(12f, -8f), style = landmarkStyle)
            drawText(textMeasurer, "Westlands", westlandsPoint + Offset(12f, -8f), style = landmarkStyle)
            drawText(textMeasurer, "JKIA Airport", jkiaPoint + Offset(12f, -8f), style = landmarkStyle)
            drawText(textMeasurer, "Kilimani", kilimaniPoint + Offset(12f, -8f), style = landmarkStyle)
            drawText(textMeasurer, "Kasarani", kasaraniPoint + Offset(12f, -8f), style = landmarkStyle)
            drawText(textMeasurer, "Karen", karenPoint + Offset(12f, -8f), style = landmarkStyle)

            // Draw Simulated Nearby Drivers (Green Dots / mini icons)
            val simulatedNearby = listOf(
                project(-1.2680, 36.8120),
                project(-1.2820, 36.8290),
                project(-1.2950, 36.7910),
                project(-1.2580, 36.7990),
                project(-1.3050, 36.8400)
            )
            for (carPos in simulatedNearby) {
                drawCircle(color = AccentEmerald.copy(alpha = 0.25f), radius = 10f * scale, center = carPos)
                drawCircle(color = AccentEmerald, radius = 5f * scale, center = carPos)
            }

            // Draw Heatmap Overlay if enabled (Nairobi Transit Historical & Real-Time Demand)
            if (showHeatmapOverlay && demandZones.isNotEmpty()) {
                for (zone in demandZones) {
                    val zoneCenter = project(zone.centerLat, zone.centerLng)
                    val baseZoneColor = Color(zone.demandLevel.colorHex)

                    // Draw sub-points (HeatPoints) for realistic blended heat clusters
                    val pointsToDraw = if (zone.heatPoints.isNotEmpty()) zone.heatPoints else listOf(
                        HeatPoint(zone.centerLat, zone.centerLng, 0.85f, 750f)
                    )

                    for (hp in pointsToDraw) {
                        val hpPos = project(hp.latitude, hp.longitude)
                        val rM = (hp.radiusMeters / 1000.0 * 32.0 * scale).toFloat().coerceIn(20f, 85f)

                        // 1. Outer dissipation halo
                        drawCircle(
                            color = baseZoneColor.copy(alpha = 0.15f * hp.intensity),
                            radius = rM * 1.6f,
                            center = hpPos
                        )
                        // 2. Mid intense heat layer
                        drawCircle(
                            color = baseZoneColor.copy(alpha = 0.32f * hp.intensity),
                            radius = rM * 1.0f,
                            center = hpPos
                        )
                        // 3. Dense epicenter core
                        drawCircle(
                            color = baseZoneColor.copy(alpha = 0.55f * hp.intensity),
                            radius = rM * 0.5f,
                            center = hpPos
                        )
                    }

                    // Pulsing Selection / Target Ring around active/selected zone
                    val isSelected = selectedZone?.id == zone.id
                    if (isSelected) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.9f),
                            radius = 32f * scale,
                            center = zoneCenter,
                            style = Stroke(width = 3f * scale)
                        )
                    }

                    // Floating Surge Multiplier Badge for this zone
                    val badgeX = zoneCenter.x
                    val badgeY = zoneCenter.y - 14f * scale
                    val surgeText = "${zone.surgeMultiplier}x"
                    val pillWidth = 56f * scale
                    val pillHeight = 22f * scale

                    drawRoundRect(
                        color = Color(0xFF1E1B2E).copy(alpha = 0.92f),
                        topLeft = Offset(badgeX - pillWidth / 2, badgeY - pillHeight / 2),
                        size = androidx.compose.ui.geometry.Size(pillWidth, pillHeight),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(11f * scale, 11f * scale)
                    )
                    drawRoundRect(
                        color = baseZoneColor,
                        topLeft = Offset(badgeX - pillWidth / 2, badgeY - pillHeight / 2),
                        size = androidx.compose.ui.geometry.Size(pillWidth, pillHeight),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(11f * scale, 11f * scale),
                        style = Stroke(width = 1.5f * scale)
                    )
                    drawText(
                        textMeasurer,
                        "🔥 $surgeText",
                        Offset(badgeX - pillWidth / 2 + 7f * scale, badgeY - 7f * scale),
                        style = TextStyle(
                            color = baseZoneColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }
            }

            // If pickup and destination exist, draw Route Line
            if (pickup != null && destination != null) {
                val pPos = project(pickup.latitude, pickup.longitude)
                val dPos = project(destination.latitude, destination.longitude)

                // Choose route color based on real-time traffic conditions
                val trafficColor = if (realTimeTrafficResult != null) {
                    Color(realTimeTrafficResult.trafficCondition.colorHex)
                } else {
                    ElectricViolet
                }

                // Build path: either from real-time polyline waypoints or smooth bezier
                val routePath = Path()
                if (realTimeTrafficResult != null && realTimeTrafficResult.polylinePoints.size >= 2) {
                    val points = realTimeTrafficResult.polylinePoints
                    val start = project(points[0].latitude, points[0].longitude)
                    routePath.moveTo(start.x, start.y)
                    for (i in 1 until points.size) {
                        val pt = project(points[i].latitude, points[i].longitude)
                        routePath.lineTo(pt.x, pt.y)
                    }
                } else {
                    routePath.moveTo(pPos.x, pPos.y)
                    val controlX = (pPos.x + dPos.x) / 2 + (if (pPos.x < dPos.x) 25f else -25f)
                    val controlY = (pPos.y + dPos.y) / 2 - 35f
                    routePath.quadraticTo(controlX, controlY, dPos.x, dPos.y)
                }

                // Route background glow & core line with traffic coloring
                drawPath(
                    path = routePath,
                    color = trafficColor.copy(alpha = 0.35f),
                    style = Stroke(width = 12f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = routePath,
                    color = trafficColor,
                    style = Stroke(width = 6f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Animated traveling particle along route
                val t = routeProgress
                val invT = 1f - t
                val controlX = (pPos.x + dPos.x) / 2 + (if (pPos.x < dPos.x) 25f else -25f)
                val controlY = (pPos.y + dPos.y) / 2 - 35f
                val particleX = invT * invT * pPos.x + 2 * invT * t * controlX + t * t * dPos.x
                val particleY = invT * invT * pPos.y + 2 * invT * t * controlY + t * t * dPos.y
                val particlePos = Offset(particleX, particleY)

                drawCircle(color = AccentEmerald.copy(alpha = 0.4f), radius = 12f * scale, center = particlePos)
                drawCircle(color = AccentEmerald, radius = 5f * scale, center = particlePos)
                drawCircle(color = Color.White, radius = 2.5f * scale, center = particlePos)

                // Midpoint Route Traffic & Fare Badge
                if (distanceKm != null || fareEstimate != null || realTimeTrafficResult != null) {
                    val midX = (pPos.x + dPos.x) / 2
                    val midY = (pPos.y + dPos.y) / 2 - 25f
                    val midPos = Offset(midX, midY)
                    
                    val badgeText = buildString {
                        val d = realTimeTrafficResult?.roadDistanceKm ?: distanceKm
                        if (d != null) append("${String.format(java.util.Locale.US, "%.1f", d)} km")
                        val dur = realTimeTrafficResult?.trafficDurationMinutes ?: durationMins
                        if (dur != null) append(" • ${dur}m")
                        if (realTimeTrafficResult != null && realTimeTrafficResult.trafficDelayMinutes > 0) {
                            append(" (+${realTimeTrafficResult.trafficDelayMinutes}m)")
                        }
                        if (fareEstimate != null) append(" • KES ${fareEstimate.toInt()}")
                    }

                    val badgeWidth = (badgeText.length * 7f + 24f).coerceAtLeast(110f)

                    drawRoundRect(
                        color = Color(0xFF1E1B2E).copy(alpha = 0.94f),
                        topLeft = midPos + Offset(-badgeWidth / 2, -14f),
                        size = androidx.compose.ui.geometry.Size(badgeWidth, 26f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(13f, 13f)
                    )
                    drawRoundRect(
                        color = trafficColor,
                        topLeft = midPos + Offset(-badgeWidth / 2, -14f),
                        size = androidx.compose.ui.geometry.Size(badgeWidth, 26f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(13f, 13f),
                        style = Stroke(width = 1.5f)
                    )
                    drawText(
                        textMeasurer,
                        badgeText,
                        midPos + Offset(-badgeWidth / 2 + 10f, -7f),
                        style = TextStyle(
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Draw Destination Pin
            if (destination != null) {
                val dPos = project(destination.latitude, destination.longitude)
                drawCircle(color = Color(0xFFD50000).copy(alpha = 0.3f), radius = 18f * scale, center = dPos)
                drawCircle(color = Color(0xFFD50000), radius = 8f * scale, center = dPos)
                drawCircle(color = Color.White, radius = 3.5f * scale, center = dPos)
                drawText(
                    textMeasurer,
                    "🏁 ${destination.name}",
                    dPos + Offset(-30f, 14f),
                    style = TextStyle(color = Color(0xFFD50000), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
            }

            // Draw Pickup Pin with Pulse Beacon
            if (pickup != null) {
                val pPos = project(pickup.latitude, pickup.longitude)
                // Outer Pulse
                drawCircle(
                    color = AccentEmerald.copy(alpha = pulseAlpha),
                    radius = pulseRadius * scale,
                    center = pPos
                )
                drawCircle(color = AccentEmerald, radius = 8f * scale, center = pPos)
                drawCircle(color = Color.White, radius = 3.5f * scale, center = pPos)
                drawText(
                    textMeasurer,
                    "📍 ${pickup.name}",
                    pPos + Offset(-25f, -24f),
                    style = TextStyle(color = AccentEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
            }

            // Draw Driver Vehicle (Active Ride with realistic vehicle-specific styling)
            if (driverLat != null && driverLng != null) {
                val driverPos = project(driverLat, driverLng)
                val isBoda = vehicleCategoryId == "cat_boda" || vehicleCapacity <= 2
                val isVan = vehicleCategoryId == "cat_xl" || vehicleCapacity >= 6
                val isLuxury = vehicleCategoryId == "cat_premium"

                // Outer animated pulsing halo
                drawCircle(
                    color = if (isBoda) Color(0xFF00C853).copy(alpha = 0.35f) else ElectricViolet.copy(alpha = 0.35f),
                    radius = (14f + pulseRadius * 0.4f) * scale,
                    center = driverPos
                )

                if (isBoda) {
                    // MOTORCYCLE / BODA: Bike body, wheels, handlebars, rider helmet
                    // Wheels
                    drawRoundRect(
                        color = Color(0xFF212121),
                        topLeft = driverPos + Offset(-3f * scale, -14f * scale),
                        size = androidx.compose.ui.geometry.Size(6f * scale, 7f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * scale, 2f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF212121),
                        topLeft = driverPos + Offset(-3f * scale, 8f * scale),
                        size = androidx.compose.ui.geometry.Size(6f * scale, 7f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * scale, 2f * scale)
                    )
                    // Handlebars
                    drawLine(
                        color = Color(0xFF455A64),
                        start = driverPos + Offset(-9f * scale, -6f * scale),
                        end = driverPos + Offset(9f * scale, -6f * scale),
                        strokeWidth = 3f * scale
                    )
                    // Fuel tank & body
                    drawRoundRect(
                        color = Color(0xFF00C853),
                        topLeft = driverPos + Offset(-4.5f * scale, -5f * scale),
                        size = androidx.compose.ui.geometry.Size(9f * scale, 12f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * scale, 3f * scale)
                    )
                    // Rider helmet (Yellow safety helmet)
                    drawCircle(
                        color = Color(0xFFFFD600),
                        radius = 4.5f * scale,
                        center = driverPos + Offset(0f, 0f)
                    )
                    drawText(
                        textMeasurer,
                        "🏍️ Boda Rider",
                        driverPos + Offset(-32f, 16f),
                        style = TextStyle(color = Color(0xFF00C853), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                } else if (isVan) {
                    // 6-SEATER VAN: Longer body, 6 visible seats, roof rails
                    drawRoundRect(
                        color = Color(0xFF1565C0),
                        topLeft = driverPos + Offset(-10f * scale, -18f * scale),
                        size = androidx.compose.ui.geometry.Size(20f * scale, 36f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f * scale, 5f * scale)
                    )
                    // Cabin windshield & windows
                    drawRoundRect(
                        color = Color(0xFF90CAF9),
                        topLeft = driverPos + Offset(-7f * scale, -14f * scale),
                        size = androidx.compose.ui.geometry.Size(14f * scale, 7f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * scale, 2f * scale)
                    )
                    // 3 rows of seats (dots)
                    for (row in 0..2) {
                        val yOffset = (-3f + row * 6.5f) * scale
                        drawCircle(Color.White, radius = 1.8f * scale, center = driverPos + Offset(-4f * scale, yOffset))
                        drawCircle(Color.White, radius = 1.8f * scale, center = driverPos + Offset(4f * scale, yOffset))
                    }
                    drawText(
                        textMeasurer,
                        "🚐 6-Seater Van",
                        driverPos + Offset(-34f, 20f),
                        style = TextStyle(color = Color(0xFF1565C0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                } else {
                    // 4-SEATER CAR (or LUXURY SEDAN)
                    val carColor = if (isLuxury) Color(0xFF1A237E) else ElectricViolet
                    // 4 Wheels
                    drawRoundRect(
                        color = Color(0xFF212121),
                        topLeft = driverPos + Offset(-12f * scale, -12f * scale),
                        size = androidx.compose.ui.geometry.Size(4f * scale, 7f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * scale, 1.5f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF212121),
                        topLeft = driverPos + Offset(8f * scale, -12f * scale),
                        size = androidx.compose.ui.geometry.Size(4f * scale, 7f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * scale, 1.5f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF212121),
                        topLeft = driverPos + Offset(-12f * scale, 6f * scale),
                        size = androidx.compose.ui.geometry.Size(4f * scale, 7f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * scale, 1.5f * scale)
                    )
                    drawRoundRect(
                        color = Color(0xFF212121),
                        topLeft = driverPos + Offset(8f * scale, 6f * scale),
                        size = androidx.compose.ui.geometry.Size(4f * scale, 7f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * scale, 1.5f * scale)
                    )
                    // Car body
                    drawRoundRect(
                        color = carColor,
                        topLeft = driverPos + Offset(-9f * scale, -14f * scale),
                        size = androidx.compose.ui.geometry.Size(18f * scale, 28f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f * scale, 4f * scale)
                    )
                    // Windshield
                    drawRoundRect(
                        color = Color(0xFFCFD8DC),
                        topLeft = driverPos + Offset(-7f * scale, -10f * scale),
                        size = androidx.compose.ui.geometry.Size(14f * scale, 5f * scale),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * scale, 1.5f * scale)
                    )
                    // 4 Visible Seats (2 front, 2 rear)
                    drawCircle(Color.White, radius = 1.8f * scale, center = driverPos + Offset(-3.5f * scale, -2f * scale))
                    drawCircle(Color.White, radius = 1.8f * scale, center = driverPos + Offset(3.5f * scale, -2f * scale))
                    drawCircle(Color.White, radius = 1.8f * scale, center = driverPos + Offset(-3.5f * scale, 5f * scale))
                    drawCircle(Color.White, radius = 1.8f * scale, center = driverPos + Offset(3.5f * scale, 5f * scale))

                    val label = if (isLuxury) "✨ Luxury Sedan" else "🚗 4-Seater Car"
                    drawText(
                        textMeasurer,
                        label,
                        driverPos + Offset(-32f, 16f),
                        style = TextStyle(color = carColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Top Status Overlay Badge
        if (statusText != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .shadow(4.dp, RoundedCornerShape(20.dp)),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isDriverMoving) AccentEmerald else ElectricViolet)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Map Control Floating Buttons (Zoom In, Zoom Out, Recenter)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FloatingActionButton(
                onClick = { scale = (scale * 1.25f).coerceAtMost(2.5f) },
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Icon(Icons.Default.Add, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
            }
            FloatingActionButton(
                onClick = { scale = (scale / 1.25f).coerceAtLeast(0.8f) },
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
            }
            FloatingActionButton(
                onClick = {
                    scale = 1f
                    panOffset = Offset.Zero
                },
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Recenter", modifier = Modifier.size(18.dp))
            }
        }

        // Nairobi Map Brand Watermark & Route Fare Pill
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (fareEstimate != null) {
                Surface(
                    color = AccentEmerald,
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Est. Fare:", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                        Text("KES ${fareEstimate.toInt()}", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    }
                }
            } else {
                Text(
                    text = "Mtaani Live Map • Nairobi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        }
    }
}
