package com.example.ui.screens.rider

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.PaymentMethod
import com.example.core.model.PaymentStatus
import com.example.core.model.Trip
import com.example.data.repository.MtaaniRepository
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentScreen(
    repository: MtaaniRepository,
    onPaymentSuccess: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTrip by repository.activeTrip.collectAsState()
    val currentUser by repository.currentUser.collectAsState()
    val driverProfile by repository.driverProfile.collectAsState()

    var selectedMethod by remember { mutableStateOf(PaymentMethod.MPESA) }
    var mpesaPhone by remember { mutableStateOf(currentUser.phone) }
    var isProcessing by remember { mutableStateOf(false) }
    var isSuccess by remember { mutableStateOf(false) }
    var receiptNumber by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Post-payment tip selection state
    var showTipSelectionUI by remember { mutableStateOf(false) }
    var selectedTipPercentage by remember { mutableIntStateOf(15) } // Default 15%
    var customTipAmount by remember { mutableStateOf("") }
    var isCustomTip by remember { mutableStateOf(false) }
    var isTipSubmitting by remember { mutableStateOf(false) }
    var tipConfirmedReceipt by remember { mutableStateOf<String?>(null) }

    val tripFare = activeTrip?.finalFare ?: 580.0
    val driverName = activeTrip?.driverName?.ifBlank { driverProfile.fullName } ?: driverProfile.fullName

    val calculatedTipAmount: Double = when {
        isCustomTip -> customTipAmount.toDoubleOrNull() ?: 0.0
        selectedTipPercentage == 0 -> 0.0
        else -> ((tripFare * selectedTipPercentage) / 100.0).roundToInt().toDouble()
    }

    val totalWithTip = tripFare + calculatedTipAmount

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (showTipSelectionUI) "Driver Tip Selection" else "Complete Trip Payment",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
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
                .padding(20.dp)
                .testTag("payment_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!showTipSelectionUI) {
                // ==================== 1. PRIMARY FARE PAYMENT FLOW ====================
                // Fare Summary Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Total Trip Amount",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "KES ${tripFare.toInt()}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = ElectricViolet
                        )
                        Text(
                            text = "Trip: ${activeTrip?.pickup?.name ?: "Nairobi"} ➔ ${activeTrip?.destination?.name ?: "CBD"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Payment Methods Tabs
                Text(
                    text = "Select Payment Method",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Start)
                )

                // M-Pesa Option
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedMethod = PaymentMethod.MPESA }
                        .testTag("mpesa_payment_option"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selectedMethod == PaymentMethod.MPESA) AccentEmerald.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    border = if (selectedMethod == PaymentMethod.MPESA) androidx.compose.foundation.BorderStroke(2.dp, AccentEmerald) else null
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AccentEmerald.copy(alpha = 0.15f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("M", fontWeight = FontWeight.Black, color = AccentEmerald, fontSize = 20.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Safaricom M-Pesa Express", fontWeight = FontWeight.Bold)
                            Text("Instant STK Push prompt on your mobile phone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RadioButton(
                            selected = selectedMethod == PaymentMethod.MPESA,
                            onClick = { selectedMethod = PaymentMethod.MPESA }
                        )
                    }
                }

                // Cash Option
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedMethod = PaymentMethod.CASH }
                        .testTag("cash_payment_option"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selectedMethod == PaymentMethod.CASH) ElectricViolet.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    border = if (selectedMethod == PaymentMethod.CASH) androidx.compose.foundation.BorderStroke(2.dp, ElectricViolet) else null
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ElectricViolet.copy(alpha = 0.15f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Payments, contentDescription = null, tint = ElectricViolet)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pay Driver with Cash", fontWeight = FontWeight.Bold)
                            Text("Hand exact cash directly to your driver", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RadioButton(
                            selected = selectedMethod == PaymentMethod.CASH,
                            onClick = { selectedMethod = PaymentMethod.CASH }
                        )
                    }
                }

                // M-Pesa Phone Input Section
                if (selectedMethod == PaymentMethod.MPESA) {
                    OutlinedTextField(
                        value = mpesaPhone,
                        onValueChange = { mpesaPhone = it },
                        label = { Text("M-Pesa Phone Number") },
                        placeholder = { Text("+254 7XX XXX XXX") },
                        leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = AccentEmerald) },
                        modifier = Modifier.fillMaxWidth().testTag("mpesa_phone_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }

                // Processing Indicator
                if (isProcessing) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AccentEmerald.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = AccentEmerald, strokeWidth = 3.dp)
                            Text("Sending Daraja M-Pesa STK Prompt...", fontWeight = FontWeight.Bold, color = AccentEmerald)
                            Text("Please check your phone screen and enter your M-Pesa PIN", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                    }
                }

                // Error alert
                errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(err, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action Pay Button
                Button(
                    onClick = {
                        if (selectedMethod == PaymentMethod.MPESA) {
                            isProcessing = true
                            repository.processPayment(PaymentMethod.MPESA, mpesaPhone) { success, ref ->
                                isProcessing = false
                                if (success) {
                                    isSuccess = true
                                    receiptNumber = ref
                                    showTipSelectionUI = true
                                } else {
                                    errorMessage = "Failed to process payment. Please try again."
                                }
                            }
                        } else {
                            repository.processPayment(PaymentMethod.CASH) { _, _ ->
                                isSuccess = true
                                showTipSelectionUI = true
                            }
                        }
                    },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_payment_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (selectedMethod == PaymentMethod.MPESA) AccentEmerald else ElectricViolet)
                ) {
                    Text(
                        text = if (selectedMethod == PaymentMethod.MPESA) "Pay KES ${tripFare.toInt()} via M-Pesa" else "Confirm Cash Payment",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            } else {
                // ==================== 2. POST-PAYMENT PERCENTAGE TIP SELECTION UI ====================
                // Success Badge
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AccentEmerald.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth().testTag("payment_success_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AccentEmerald,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                        }
                        Column {
                            Text("Payment Confirmed!", fontWeight = FontWeight.Bold, color = AccentEmerald, fontSize = 16.sp)
                            Text(
                                if (receiptNumber.isNotBlank()) "M-Pesa Ref: $receiptNumber" else "Trip Fare of KES ${tripFare.toInt()} Paid",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Driver Tip Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ElectricViolet.copy(alpha = 0.12f),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(32.dp))
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Show appreciation for $driverName",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "100% of your tip goes directly to your driver's wallet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        // Percentage Tip Selector Chips
                        Text(
                            text = "Choose a percentage tip:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        // Percentage row: 0%, 10%, 15%, 20%, 25%
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val tipOptions = listOf(
                                Triple(0, "No Tip", 0.0),
                                Triple(10, "10%", ((tripFare * 10) / 100).roundToInt().toDouble()),
                                Triple(15, "15%", ((tripFare * 15) / 100).roundToInt().toDouble()),
                                Triple(20, "20%", ((tripFare * 20) / 100).roundToInt().toDouble()),
                                Triple(25, "25%", ((tripFare * 25) / 100).roundToInt().toDouble())
                            )

                            tipOptions.forEach { (pct, label, amount) ->
                                val isSelected = !isCustomTip && selectedTipPercentage == pct
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            isCustomTip = false
                                            selectedTipPercentage = pct
                                        }
                                        .testTag("tip_percentage_${pct}"),
                                    border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (amount > 0) {
                                            Text(
                                                text = "+KES ${amount.toInt()}",
                                                fontSize = 10.sp,
                                                color = if (isSelected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Custom tip toggle & field
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { isCustomTip = !isCustomTip }
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isCustomTip) "Use percentage presets" else "Enter custom amount")
                            }
                        }

                        if (isCustomTip) {
                            OutlinedTextField(
                                value = customTipAmount,
                                onValueChange = { customTipAmount = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Custom Tip Amount (KES)") },
                                placeholder = { Text("e.g. 100") },
                                leadingIcon = { Text("KES", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp)) },
                                modifier = Modifier.fillMaxWidth().testTag("custom_tip_input"),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                        }

                        // Breakdown summary
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Base Ride Fare:", style = MaterialTheme.typography.bodySmall)
                                    Text("KES ${tripFare.toInt()}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Driver Tip (${if (isCustomTip) "Custom" else "$selectedTipPercentage%"}):",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (calculatedTipAmount > 0) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        if (calculatedTipAmount > 0) "+KES ${calculatedTipAmount.toInt()}" else "KES 0",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (calculatedTipAmount > 0) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Divider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Grand Total:", fontWeight = FontWeight.Bold)
                                    Text("KES ${totalWithTip.toInt()}", fontWeight = FontWeight.Black, color = ElectricViolet, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }

                if (isTipSubmitting) {
                    CircularProgressIndicator(color = ElectricViolet, modifier = Modifier.size(32.dp))
                }

                // Tip submission button
                Button(
                    onClick = {
                        val tripId = activeTrip?.id ?: "trip_active"
                        if (calculatedTipAmount > 0) {
                            isTipSubmitting = true
                            repository.submitPostPaymentTip(
                                tripId = tripId,
                                tipAmount = calculatedTipAmount,
                                tipPercentage = if (isCustomTip) 0 else selectedTipPercentage,
                                mpesaPhoneNumber = mpesaPhone
                            ) { success, ref ->
                                isTipSubmitting = false
                                onPaymentSuccess()
                            }
                        } else {
                            onPaymentSuccess()
                        }
                    },
                    enabled = !isTipSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_tip_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (calculatedTipAmount > 0) AccentEmerald else ElectricViolet
                    )
                ) {
                    Text(
                        text = if (calculatedTipAmount > 0) "Send KES ${calculatedTipAmount.toInt()} Tip to Driver" else "Skip Tip & Continue to Rating",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                if (calculatedTipAmount > 0) {
                    TextButton(
                        onClick = onPaymentSuccess,
                        modifier = Modifier.testTag("skip_tip_button")
                    ) {
                        Text("No thanks, skip tip and rate driver", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatingScreen(
    repository: MtaaniRepository,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTrip by repository.activeTrip.collectAsState()
    val driverProfile by repository.driverProfile.collectAsState()

    val driverName = activeTrip?.driverName?.ifBlank { driverProfile.fullName } ?: driverProfile.fullName
    val vehiclePlate = activeTrip?.vehiclePlate?.ifBlank { driverProfile.registrationPlate } ?: driverProfile.registrationPlate
    val vehicleModel = activeTrip?.vehicleMakeModel?.ifBlank { "${driverProfile.vehicleMake} ${driverProfile.vehicleModel}" } ?: "${driverProfile.vehicleMake} ${driverProfile.vehicleModel}"

    var ratingStars by remember { mutableIntStateOf(5) }
    var reviewText by remember { mutableStateOf("") }
    var selectedTip by remember { mutableDoubleStateOf(0.0) }
    val selectedCompliments = remember { mutableStateListOf<String>() }

    val compliments = listOf(
        "✨ Clean Vehicle",
        "🧭 Great Route Knowledge",
        "🛡️ Safe & Smooth Driving",
        "😊 Polite & Friendly",
        "⏱️ Punctual Arrival",
        "🎵 Nice Music",
        "❄️ Good Air Conditioning"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rate Your Ride", fontWeight = FontWeight.Bold) }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("rating_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Driver avatar & info
            Surface(
                shape = CircleShape,
                color = ElectricViolet.copy(alpha = 0.15f),
                modifier = Modifier.size(76.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(44.dp))
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "How was your trip with $driverName?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "$vehicleModel • $vehiclePlate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Star Rating Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..5) {
                    IconButton(
                        onClick = { ratingStars = i },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("star_rating_$i")
                    ) {
                        Icon(
                            if (i <= ratingStars) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Star $i",
                            tint = if (i <= ratingStars) Color(0xFFFFB300) else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }

            Text(
                text = when (ratingStars) {
                    5 -> "⭐ 5.0 - Exceptional Service!"
                    4 -> "⭐ 4.0 - Great Ride"
                    3 -> "⭐ 3.0 - Average Trip"
                    2 -> "⭐ 2.0 - Below Expectations"
                    else -> "⭐ 1.0 - Poor Experience"
                },
                fontWeight = FontWeight.Bold,
                color = ElectricViolet
            )

            // Compliment Chips
            Text("Select Compliments", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                compliments.forEach { comp ->
                    val isChecked = selectedCompliments.contains(comp)
                    FilterChip(
                        selected = isChecked,
                        onClick = {
                            if (isChecked) selectedCompliments.remove(comp) else selectedCompliments.add(comp)
                        },
                        label = { Text(comp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Driver Tip Option
            Text("Add a Driver Tip (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0.0, 50.0, 100.0, 200.0).forEach { tip ->
                    val isSelected = selectedTip == tip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) AccentEmerald else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTip = tip }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = if (tip == 0.0) "No Tip" else "+${tip.toInt()}",
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Feedback review input
            OutlinedTextField(
                value = reviewText,
                onValueChange = { reviewText = it },
                label = { Text("Leave feedback comments (optional)") },
                placeholder = { Text("e.g. John arrived promptly, smooth driving along Waiyaki Way...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rating_feedback_input"),
                shape = RoundedCornerShape(12.dp),
                maxLines = 3
            )

            // Submit Button
            Button(
                onClick = {
                    repository.submitRiderRating(
                        stars = ratingStars,
                        feedback = reviewText.trim(),
                        compliments = selectedCompliments.toList(),
                        tipAmount = selectedTip
                    )
                    onFinish()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_rating_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
            ) {
                Text("Submit Rating to Driver Profile", fontWeight = FontWeight.Bold)
            }
        }
    }
}
