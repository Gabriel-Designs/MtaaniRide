package com.example.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.*
import com.example.data.repository.MtaaniRepository
import com.example.ui.components.InteractiveNairobiMap
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    repository: MtaaniRepository,
    onNavigateToLiveMap: () -> Unit,
    onNavigateToDrivers: () -> Unit,
    onNavigateToPricing: () -> Unit,
    onNavigateToAuditLogs: () -> Unit,
    onNavigateToSupportQueue: () -> Unit,
    onSwitchToRiderMode: () -> Unit,
    onSwitchToDriverMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allTrips by repository.allTrips.collectAsState()
    val allDrivers by repository.allDrivers.collectAsState()
    val supportTickets by repository.supportTickets.collectAsState()
    val auditLogs by repository.auditLogs.collectAsState()

    val pendingDrivers = allDrivers.count { it.verificationStatus == DriverVerificationStatus.UNDER_REVIEW }
    val onlineDrivers = allDrivers.count { it.isOnline }
    val totalRevenue = allTrips.sumOf { it.finalFare }
    val platformCommission = totalRevenue * 0.18

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mtaani", fontWeight = FontWeight.ExtraBold, color = ElectricViolet, fontSize = 20.sp)
                        Text("Admin", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFD50000).copy(alpha = 0.15f),
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            Text(
                                text = "SUPER ADMIN",
                                color = Color(0xFFD50000),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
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
                .testTag("admin_dashboard_scroll"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Switcher Pills
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onSwitchToRiderMode,
                        label = { Text("🚗 Rider Mode") },
                        modifier = Modifier.testTag("admin_to_rider_mode")
                    )
                    FilterChip(
                        selected = false,
                        onClick = onSwitchToDriverMode,
                        label = { Text("🚖 Driver Partner") },
                        modifier = Modifier.testTag("admin_to_driver_mode")
                    )
                    FilterChip(
                        selected = true,
                        onClick = { },
                        label = { Text("🛡️ Admin Portal", fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Platform Revenue Metrics Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Gross Platform Booking Value (GMV)", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
                        Text("KES ${totalRevenue.toInt()}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color.White)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Net Platform Commission (18%): KES ${platformCommission.toInt()}", color = AccentEmerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("${allTrips.size} Total Trips", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                        }
                    }
                }
            }

            // Key Operations Metrics Grid
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Online Drivers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$onlineDrivers / ${allDrivers.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = AccentEmerald)
                            Text("Nairobi Fleet Active", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Pending KYC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$pendingDrivers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFF9800))
                            Text("Driver reviews", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Administrative Control Modules Navigation
            item {
                Text("Operational Management Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            item {
                ListItem(
                    headlineContent = { Text("Live Fleet Operations Map", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("View live driver GPS positions, active trips & zone demand heatmaps") },
                    leadingContent = {
                        Surface(shape = CircleShape, color = ElectricViolet.copy(alpha = 0.15f), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Map, contentDescription = null, tint = ElectricViolet) }
                        }
                    },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).clickable { onNavigateToLiveMap() }
                )
            }

            item {
                ListItem(
                    headlineContent = { Text("Driver Verification & KYC", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Approve, review, or suspend drivers and compliance documents") },
                    leadingContent = {
                        Surface(shape = CircleShape, color = AccentEmerald.copy(alpha = 0.15f), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Badge, contentDescription = null, tint = AccentEmerald) }
                        }
                    },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).clickable { onNavigateToDrivers() }
                )
            }

            item {
                ListItem(
                    headlineContent = { Text("Dynamic Fare & Surge Engine", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Configure category base rates, per-km rates, and surge multipliers") },
                    leadingContent = {
                        Surface(shape = CircleShape, color = Color(0xFFFF9800).copy(alpha = 0.15f), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Tune, contentDescription = null, tint = Color(0xFFFF9800)) }
                        }
                    },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).clickable { onNavigateToPricing() }
                )
            }

            item {
                ListItem(
                    headlineContent = { Text("Support Tickets & Disputes (${supportTickets.size})", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Resolve rider & driver complaints, lost item reports, fare refunds") },
                    leadingContent = {
                        Surface(shape = CircleShape, color = Color(0xFF00B0FF).copy(alpha = 0.15f), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.SupportAgent, contentDescription = null, tint = Color(0xFF00B0FF)) }
                        }
                    },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).clickable { onNavigateToSupportQueue() }
                )
            }

            item {
                ListItem(
                    headlineContent = { Text("Security Audit Logs (${auditLogs.size})", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Authoritative immutable logs of privileged system actions") },
                    leadingContent = {
                        Surface(shape = CircleShape, color = Color(0xFF9C27B0).copy(alpha = 0.15f), modifier = Modifier.size(42.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Security, contentDescription = null, tint = Color(0xFF9C27B0)) }
                        }
                    },
                    trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).clickable { onNavigateToAuditLogs() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDriverMgmtScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allDrivers by repository.allDrivers.collectAsState()
    var selectedFilter by remember { mutableStateOf("ALL") }

    val filteredDrivers = remember(allDrivers, selectedFilter) {
        when (selectedFilter) {
            "UNDER_REVIEW" -> allDrivers.filter { it.verificationStatus == DriverVerificationStatus.UNDER_REVIEW }
            "APPROVED" -> allDrivers.filter { it.verificationStatus == DriverVerificationStatus.APPROVED }
            "SUSPENDED" -> allDrivers.filter { it.verificationStatus == DriverVerificationStatus.SUSPENDED }
            else -> allDrivers
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Driver Verification & KYC") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "UNDER_REVIEW", "APPROVED", "SUSPENDED").forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.replace("_", " ")) }
                        )
                    }
                }
            }

            items(filteredDrivers) { driver ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(driver.fullName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Tel: ${driver.phone} • ID: ${driver.nationalId}", style = MaterialTheme.typography.bodySmall)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when (driver.verificationStatus) {
                                    DriverVerificationStatus.APPROVED -> AccentEmerald.copy(alpha = 0.15f)
                                    DriverVerificationStatus.UNDER_REVIEW -> Color(0xFFFF9800).copy(alpha = 0.15f)
                                    else -> Color(0xFFFFEBEE)
                                }
                            ) {
                                Text(
                                    text = driver.verificationStatus.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = when (driver.verificationStatus) {
                                        DriverVerificationStatus.APPROVED -> AccentEmerald
                                        DriverVerificationStatus.UNDER_REVIEW -> Color(0xFFFF9800)
                                        else -> Color(0xFFD50000)
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text("Vehicle: ${driver.vehicleMake} ${driver.vehicleModel} (${driver.registrationPlate}) • ${driver.vehicleColor}", style = MaterialTheme.typography.bodySmall)

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (driver.verificationStatus != DriverVerificationStatus.APPROVED) {
                                Button(
                                    onClick = { repository.adminApproveDriver(driver.driverId) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Approve Driver")
                                }
                            }
                            if (driver.verificationStatus == DriverVerificationStatus.APPROVED) {
                                OutlinedButton(
                                    onClick = { repository.adminSuspendDriver(driver.driverId, "Admin suspension") },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD50000)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Suspend")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPricingScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories by repository.vehicleCategories.collectAsState()
    var successMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fare & Surge Engine Config") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Authoritative Pricing Formula: Base Fare + (KM × Rate) + (Min × Rate) + Booking Fee × Surge Multiplier",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (successMsg != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AccentEmerald.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(successMsg!!, color = AccentEmerald, fontWeight = FontWeight.Bold, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            items(categories) { cat ->
                var baseInput by remember(cat) { mutableStateOf(cat.baseFare.toString()) }
                var perKmInput by remember(cat) { mutableStateOf(cat.perKmRate.toString()) }
                var minFareInput by remember(cat) { mutableStateOf(cat.minimumFare.toString()) }
                var surgeSlider by remember(cat) { mutableFloatStateOf(cat.surgeMultiplier.toFloat()) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(cat.iconEmoji, fontSize = 20.sp)
                            Text(cat.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = baseInput,
                                onValueChange = { baseInput = it },
                                label = { Text("Base (KES)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = perKmInput,
                                onValueChange = { perKmInput = it },
                                label = { Text("Per Km (KES)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = minFareInput,
                                onValueChange = { minFareInput = it },
                                label = { Text("Min Fare") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }

                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Surge Multiplier", style = MaterialTheme.typography.bodySmall)
                                Text("${(surgeSlider * 10).toInt() / 10.0}x", fontWeight = FontWeight.Bold, color = ElectricViolet)
                            }
                            Slider(
                                value = surgeSlider,
                                onValueChange = { surgeSlider = it },
                                valueRange = 1.0f..3.0f,
                                steps = 20
                            )
                        }

                        Button(
                            onClick = {
                                val base = baseInput.toDoubleOrNull() ?: cat.baseFare
                                val km = perKmInput.toDoubleOrNull() ?: cat.perKmRate
                                val minF = minFareInput.toDoubleOrNull() ?: cat.minimumFare
                                repository.adminUpdateCategoryPricing(cat.id, base, km, cat.perMinuteRate, minF, surgeSlider.toDouble())
                                successMsg = "Updated ${cat.name} pricing rule successfully"
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Save Pricing for ${cat.name}")
                        }
                    }
                }
            }
        }
    }
}
