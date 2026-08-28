package com.example.ui.screens.driver

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.DriverDailyEarnings
import com.example.core.model.DriverWeeklySummary
import com.example.data.repository.MtaaniRepository
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet

/**
 * Driver Visual Earnings Summary & Performance Metrics Dashboard.
 * Utilizes a modern recharts-style visual palette, customizable bar charts,
 * daily breakdown analytics, and KPI performance scorecards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverEarningsPerformanceScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    onNavigateToWallet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val weeklySummary by repository.driverWeeklySummary.collectAsState()
    val driverProfile by repository.driverProfile.collectAsState()

    var selectedTab by remember { mutableStateOf(0) } // 0: Weekly Overview, 1: Daily Trends
    var selectedDayIndex by remember { mutableStateOf(4) } // Default to Fri (highest earning day)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Performance & Earnings", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(weeklySummary.weekLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { repository.refreshDriverPerformance() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // Header Earnings Banner
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    elevation = CardDefaults.cardElevation(2.dp),
                    modifier = Modifier.fillMaxWidth().testTag("driver_earnings_hero_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Total Net Earnings",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AccentEmerald.copy(alpha = 0.15f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(14.dp))
                                    Text("+${weeklySummary.comparisonWithLastWeekPercent}% vs last week", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentEmerald)
                                }
                            }
                        }

                        Text(
                            text = "KES %,.2f".format(weeklySummary.totalNetEarnings),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Gross Fares", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("KES %,.0f".format(weeklySummary.totalGrossFares), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Column {
                                Text("Tips (100% kept)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("KES %,.0f".format(weeklySummary.totalTips), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AccentEmerald)
                            }
                            Column {
                                Text("Trips / Hours", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${weeklySummary.totalTrips} trips • ${weeklySummary.totalHoursOnline.toInt()} hrs", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // Tab Selector (Recharts-style Visuals)
            item {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = ElectricViolet
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Weekly Earnings Bar Chart", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Daily Performance Curve", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                    )
                }
            }

            // Interactive Chart Canvas (Recharts visual analog)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth().testTag("recharts_earnings_visualizer")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedTab == 0) "Daily Net Earnings (KES)" else "Trips Completed Trend",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(8.dp).background(ElectricViolet, CircleShape))
                                Text("Net", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Box(modifier = Modifier.size(8.dp).background(AccentEmerald, CircleShape))
                                Text("Tips", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (selectedTab == 0) {
                            // Recharts-style Bar Chart
                            RechartsBarChart(
                                dailyData = weeklySummary.dailyBreakdown,
                                selectedIndex = selectedDayIndex,
                                onSelectDay = { selectedDayIndex = it }
                            )
                        } else {
                            // Trend Line & Area Chart
                            RechartsTrendChart(
                                dailyData = weeklySummary.dailyBreakdown
                            )
                        }
                    }
                }
            }

            // Detailed Day Card
            item {
                val selectedDay = weeklySummary.dailyBreakdown.getOrNull(selectedDayIndex) ?: weeklySummary.dailyBreakdown.first()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedDay.dayOfWeek} (${selectedDay.dateLabel}) Breakdown",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ElectricViolet.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "${selectedDay.tripsCompleted} Trips • ${selectedDay.hoursOnline} hrs",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricViolet,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DailyMetricItem(label = "Gross Fare", value = "KES %,.0f".format(selectedDay.grossFare))
                            DailyMetricItem(label = "Tips Earned", value = "KES %,.0f".format(selectedDay.tipEarnings), color = AccentEmerald)
                            DailyMetricItem(label = "Estimated Fuel", value = "KES %,.0f".format(selectedDay.fuelCostEstimate))
                            DailyMetricItem(label = "Net Earnings", value = "KES %,.0f".format(selectedDay.netEarnings), color = ElectricViolet)
                        }
                    }
                }
            }

            // Key Driver Performance KPIs
            item {
                Text("Driver Performance Metrics", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PerformanceKpiCard(
                        title = "Acceptance Rate",
                        value = "${weeklySummary.acceptanceRate}%",
                        subtext = "Goal: >90%",
                        isGood = weeklySummary.acceptanceRate >= 90,
                        icon = Icons.Default.ThumbUp,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiCard(
                        title = "Cancellation",
                        value = "${weeklySummary.cancellationRate}%",
                        subtext = "Goal: <4%",
                        isGood = weeklySummary.cancellationRate <= 4,
                        icon = Icons.Default.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiCard(
                        title = "Rating",
                        value = "%.2f ★".format(weeklySummary.averageCustomerRating),
                        subtext = "Top Driver Tier",
                        isGood = weeklySummary.averageCustomerRating >= 4.8,
                        icon = Icons.Default.Star,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Daily Target Goal Progress
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Today's Earning Goal", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("KES %,.0f / KES 5,000".format(driverProfile.todayEarnings), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElectricViolet)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val progress = (driverProfile.todayEarnings / 5000.0).coerceIn(0.0, 1.0).toFloat()
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = ElectricViolet,
                            trackColor = MaterialTheme.colorScheme.surface
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (progress >= 1f) "🎉 Daily target achieved! Fantastic performance!" else "Keep going! Only KES %,.0f remaining to meet your daily target.".format(5000 - driverProfile.todayEarnings),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Payout Button
            item {
                Button(
                    onClick = onNavigateToWallet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("driver_withdraw_payout_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Instant M-Pesa Payout (Bal: KES %,.0f)".format(driverProfile.walletBalance), fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun RechartsBarChart(
    dailyData: List<DriverDailyEarnings>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxEarnings = remember(dailyData) {
        dailyData.maxOfOrNull { it.netEarnings }?.coerceAtLeast(1000.0) ?: 7000.0
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(dailyData) {
                        detectTapGestures { offset ->
                            val barWidthTotal = size.width / dailyData.size
                            val index = (offset.x / barWidthTotal).toInt().coerceIn(0, dailyData.size - 1)
                            onSelectDay(index)
                        }
                    }
            ) {
                val chartHeight = size.height - 24.dp.toPx()
                val totalBars = dailyData.size
                val barSlotWidth = size.width / totalBars
                val barWidth = barSlotWidth * 0.55f

                // Draw background grid horizontal lines
                val gridLines = 4
                for (i in 0..gridLines) {
                    val y = (chartHeight / gridLines) * i
                    drawLine(
                        color = Color.LightGray.copy(alpha = 0.3f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Draw Bars
                dailyData.forEachIndexed { i, day ->
                    val fraction = (day.netEarnings / maxEarnings).toFloat().coerceIn(0.05f, 1f)
                    val barHeight = chartHeight * fraction
                    val x = i * barSlotWidth + (barSlotWidth - barWidth) / 2
                    val y = chartHeight - barHeight

                    val isSelected = i == selectedIndex
                    val brush = if (isSelected) {
                        Brush.verticalGradient(listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF8B5CF6).copy(alpha = 0.6f), Color(0xFF6D28D9).copy(alpha = 0.4f)))
                    }

                    // Main Bar
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )

                    // Tip Top Accent
                    if (day.tipEarnings > 0) {
                        val tipFraction = (day.tipEarnings / maxEarnings).toFloat().coerceIn(0.02f, 0.2f)
                        val tipHeight = chartHeight * tipFraction
                        drawRoundRect(
                            color = Color(0xFF10B981),
                            topLeft = Offset(x, y - tipHeight),
                            size = Size(barWidth, tipHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }
        }

        // X-Axis Day Labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            dailyData.forEachIndexed { index, day ->
                val isSelected = index == selectedIndex
                Text(
                    text = day.dayOfWeek,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { onSelectDay(index) }
                )
            }
        }
    }
}

@Composable
fun RechartsTrendChart(
    dailyData: List<DriverDailyEarnings>,
    modifier: Modifier = Modifier
) {
    val maxTrips = remember(dailyData) {
        dailyData.maxOfOrNull { it.tripsCompleted }?.coerceAtLeast(5) ?: 15
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val chartHeight = size.height - 24.dp.toPx()
            val totalPoints = dailyData.size
            val stepX = size.width / (totalPoints - 1).coerceAtLeast(1)

            val path = Path()
            val fillPath = Path()

            val points = dailyData.mapIndexed { i, day ->
                val x = i * stepX
                val y = chartHeight - (day.tripsCompleted.toFloat() / maxTrips) * chartHeight
                Offset(x, y)
            }

            if (points.isNotEmpty()) {
                path.moveTo(points.first().x, points.first().y)
                fillPath.moveTo(points.first().x, chartHeight)
                fillPath.lineTo(points.first().x, points.first().y)

                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val cx = (prev.x + curr.x) / 2
                    path.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    fillPath.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                }

                fillPath.lineTo(points.last().x, chartHeight)
                fillPath.close()

                // Draw Gradient Fill
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF8B5CF6).copy(alpha = 0.35f), Color.Transparent)
                    )
                )

                // Draw Stroke Line
                drawPath(
                    path = path,
                    color = Color(0xFF6D28D9),
                    style = Stroke(width = 3.dp.toPx())
                )

                // Draw Points
                points.forEach { pt ->
                    drawCircle(Color.White, radius = 5.dp.toPx(), center = pt)
                    drawCircle(Color(0xFF6D28D9), radius = 3.5.dp.toPx(), center = pt)
                }
            }
        }
    }
}

@Composable
fun DailyMetricItem(
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Column {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun PerformanceKpiCard(
    title: String,
    value: String,
    subtext: String,
    isGood: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (isGood) AccentEmerald else ElectricViolet,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(title, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(subtext, fontSize = 9.sp, color = if (isGood) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
