package com.example.ui.screens.common

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.*
import com.example.data.repository.MtaaniRepository
import com.example.data.repository.NairobiGeospatialEngine
import com.example.ui.components.InteractiveNairobiMap
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripHistoryScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allTrips by repository.allTrips.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trip History") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        if (allTrips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("No previous trips found", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(allTrips) { trip ->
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
                                Text(trip.categoryName, fontWeight = FontWeight.Bold, color = ElectricViolet)
                                Text("KES ${trip.finalFare.toInt()}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            }
                            Text("📍 Pickup: ${trip.pickup.name}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("🏁 Destination: ${trip.destination.name}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Driver: ${trip.driverName.ifEmpty { "Assigned Partner" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                trip.mpesaReceiptNumber?.let { ref ->
                                    Text("M-Pesa: $ref", style = MaterialTheme.typography.labelSmall, color = AccentEmerald, fontWeight = FontWeight.Bold)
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
fun SavedPlacesScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val savedPlaces by repository.savedPlaces.collectAsState(initial = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }
    var placeTitle by remember { mutableStateOf("") }
    var selectedLandmark by remember { mutableStateOf(NairobiGeospatialEngine.POPULAR_PLACES[0]) }
    var placeType by remember { mutableStateOf("HOME") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved Places") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = ElectricViolet,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Place")
            }
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(savedPlaces) { place ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    ListItem(
                        headlineContent = { Text(place.title, fontWeight = FontWeight.Bold) },
                        supportingContent = { Text(place.address, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = {
                            Surface(shape = CircleShape, color = ElectricViolet.copy(alpha = 0.15f), modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        when (place.placeType) {
                                            "HOME" -> Icons.Default.Home
                                            "WORK" -> Icons.Default.Work
                                            "GYM" -> Icons.Default.FitnessCenter
                                            else -> Icons.Default.Star
                                        },
                                        contentDescription = null,
                                        tint = ElectricViolet
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            IconButton(onClick = { repository.deleteSavedPlace(place.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFD50000))
                            }
                        }
                    )
                }
            }
        }

        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Add Saved Destination") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = placeTitle,
                            onValueChange = { placeTitle = it },
                            label = { Text("Label (e.g. My Apartment, Gym)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Select Nairobi Location:", style = MaterialTheme.typography.labelSmall)
                        NairobiGeospatialEngine.POPULAR_PLACES.take(5).forEach { p ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { selectedLandmark = p }
                            ) {
                                RadioButton(selected = selectedLandmark.placeId == p.placeId, onClick = { selectedLandmark = p })
                                Text(p.name, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (placeTitle.isNotBlank()) {
                                repository.addSavedPlace(placeTitle, selectedLandmark.address, selectedLandmark.latitude, selectedLandmark.longitude, placeType)
                                showAddDialog = false
                                placeTitle = ""
                            }
                        }
                    ) {
                        Text("Save Place")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromotionsScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val promotions by repository.promotions.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Promotions & Referral") },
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
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Referral Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Invite Friends & Earn Free Rides", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "Share your unique referral code. When your friend takes their first ride, both of you earn KES 250 in Mtaani wallet credits.",
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodySmall
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(currentUser.referralCode, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color.White)
                                Button(
                                    onClick = {
                                        val shareIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, "Use my code ${currentUser.referralCode} to get KES 250 off your first MtaaniRide! Download: https://mtaaniride.co.ke")
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Referral Code"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Share Code", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Active Nairobi Promo Codes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(promotions) { p ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.code, fontWeight = FontWeight.Black, color = ElectricViolet, fontSize = 16.sp)
                            Text("Valid till ${p.expiresAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(p.title, fontWeight = FontWeight.Bold)
                        Text(p.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosSafetyScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()
    val activeTrip by repository.activeTrip.collectAsState()
    val context = LocalContext.current
    var isAlertSent by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Emergency & Safety Hub") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // SOS Main Button
            Surface(
                shape = CircleShape,
                color = Color(0xFFD50000),
                modifier = Modifier
                    .size(110.dp)
                    .shadow(12.dp, CircleShape)
                    .clickable {
                        repository.triggerSosAlert()
                        isAlertSent = true
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                        Text("SOS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    }
                }
            }

            Text("Press to Trigger Emergency Alert", fontWeight = FontWeight.Bold, fontSize = 16.sp)

            if (isAlertSent) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFEBEE),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("🚨 Operations Safety Alert Triggered", fontWeight = FontWeight.Bold, color = Color(0xFFD50000))
                        Text(
                            "Mtaani 24/7 Safety Command Centre has received your live telemetry and coordinates. An emergency dispatcher is monitoring.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Quick Call Emergency Services
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                ListItem(
                    headlineContent = { Text("Call National Police / Emergency (999 / 112)", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text("Direct Kenya Police & Ambulance Hotline") },
                    leadingContent = {
                        Icon(Icons.Default.LocalPolice, contentDescription = null, tint = Color(0xFFD50000))
                    },
                    modifier = Modifier.clickable {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:999"))
                        context.startActivity(intent)
                    }
                )
            }

            // Contact Next of Kin
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                ListItem(
                    headlineContent = { Text("Call Next of Kin: ${currentUser.emergencyContactName}", fontWeight = FontWeight.Bold) },
                    supportingContent = { Text(currentUser.emergencyContactPhone) },
                    leadingContent = {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = AccentEmerald)
                    },
                    modifier = Modifier.clickable {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${currentUser.emergencyContactPhone}"))
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentUser by repository.currentUser.collectAsState()

    var nameInput by remember { mutableStateOf(currentUser.name) }
    var phoneInput by remember { mutableStateOf(currentUser.phone) }
    var emailInput by remember { mutableStateOf(currentUser.email) }
    var kinNameInput by remember { mutableStateOf(currentUser.emergencyContactName) }
    var kinPhoneInput by remember { mutableStateOf(currentUser.emergencyContactPhone) }
    var isSaved by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account Profile") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.Default.Logout, contentDescription = "Sign Out", tint = Color(0xFFD50000))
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
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ElectricViolet.copy(alpha = 0.15f),
                modifier = Modifier.size(72.dp).align(Alignment.CenterHorizontally)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(40.dp))
                }
            }

            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Full Name") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = phoneInput,
                onValueChange = { phoneInput = it },
                label = { Text("Phone Number") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = emailInput,
                onValueChange = { emailInput = it },
                label = { Text("Email Address") },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Emergency Next of Kin Contact", fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = kinNameInput,
                onValueChange = { kinNameInput = it },
                label = { Text("Emergency Contact Name") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = kinPhoneInput,
                onValueChange = { kinPhoneInput = it },
                label = { Text("Emergency Contact Phone") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    repository.updateUserProfile(nameInput, phoneInput, emailInput, kinNameInput, kinPhoneInput)
                    isSaved = true
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
            ) {
                Text("Save Profile Changes", fontWeight = FontWeight.Bold)
            }

            if (isSaved) {
                Text("Profile saved successfully!", color = AccentEmerald, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD50000))
            ) {
                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out / Switch Account", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tickets by repository.supportTickets.collectAsState()
    var showNewTicketDialog by remember { mutableStateOf(false) }
    var selectedCat by remember { mutableStateOf("Lost Item") }
    var subjectInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Support & Dispute Resolution") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewTicketDialog = true },
                containerColor = ElectricViolet,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Ticket")
            }
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Your Support Tickets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(tickets) { ticket ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ticket.subject, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = when (ticket.status) {
                                    TicketStatus.RESOLVED -> AccentEmerald.copy(alpha = 0.15f)
                                    TicketStatus.IN_PROGRESS -> Color(0xFF00B0FF).copy(alpha = 0.15f)
                                    else -> Color(0xFFFF9800).copy(alpha = 0.15f)
                                }
                            ) {
                                Text(
                                    text = ticket.status.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = when (ticket.status) {
                                        TicketStatus.RESOLVED -> AccentEmerald
                                        TicketStatus.IN_PROGRESS -> Color(0xFF00B0FF)
                                        else -> Color(0xFFFF9800)
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text("Category: ${ticket.category}", style = MaterialTheme.typography.labelSmall, color = ElectricViolet)
                        Text(ticket.message, style = MaterialTheme.typography.bodySmall)
                        ticket.agentNotes?.let { notes ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) {
                                Text("Agent Response: $notes", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                }
            }
        }

        if (showNewTicketDialog) {
            AlertDialog(
                onDismissRequest = { showNewTicketDialog = false },
                title = { Text("Report Issue / Contact Support") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Category:")
                        listOf("Lost Item", "Incorrect Fare / Overcharge", "Driver Feedback", "App Technical Issue").forEach { cat ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { selectedCat = cat }) {
                                RadioButton(selected = selectedCat == cat, onClick = { selectedCat = cat })
                                Text(cat, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        OutlinedTextField(
                            value = subjectInput,
                            onValueChange = { subjectInput = it },
                            label = { Text("Subject") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            label = { Text("Message Details") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 4
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (subjectInput.isNotBlank()) {
                                repository.submitSupportTicket(selectedCat, subjectInput, messageInput)
                                showNewTicketDialog = false
                            }
                        }
                    ) {
                        Text("Submit Ticket")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNewTicketDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLiveMapScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allDrivers by repository.allDrivers.collectAsState()
    val activeTrip by repository.activeTrip.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nairobi Fleet Operations Map") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                InteractiveNairobiMap(
                    pickup = activeTrip?.pickup,
                    destination = activeTrip?.destination,
                    driverLat = allDrivers.firstOrNull { it.isOnline }?.currentLat,
                    driverLng = allDrivers.firstOrNull { it.isOnline }?.currentLng,
                    statusText = "${allDrivers.count { it.isOnline }} Online Vehicles Tracked",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAuditLogsScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logs by repository.auditLogs.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Security Audit Logs") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(logs) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action, fontWeight = FontWeight.Bold, color = ElectricViolet)
                            Text(log.adminName, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                        Text("Target: ${log.targetResource}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
