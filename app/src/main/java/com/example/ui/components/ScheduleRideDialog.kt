package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.model.LocationPoint
import com.example.core.model.PaymentMethod
import com.example.core.model.VehicleCategory
import com.example.data.repository.MtaaniRepository
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet
import java.text.SimpleDateFormat
import java.util.*

/**
 * Dialog enabling riders to schedule future trips with Firestore persistence
 * and automated driver dispatch notification alerts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleRideDialog(
    repository: MtaaniRepository,
    currentPickup: LocationPoint,
    currentDestination: LocationPoint?,
    onDismiss: () -> Unit,
    onRideScheduled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicleCategories by repository.vehicleCategories.collectAsState()

    var selectedDayOption by remember { mutableStateOf("Tomorrow") } // "Today", "Tomorrow", "In 2 Days"
    var selectedTimeOption by remember { mutableStateOf("07:00 AM") }
    var selectedCategory by remember { mutableStateOf(vehicleCategories.firstOrNull() ?: VehicleCategory("cat_economy", "Mtaani Economy", "", 4, 150.0, 35.0, 4.0, 30.0, 200.0, 1.0, 3, "🚗")) }
    var specialNotes by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    // Popular predefined times
    val timeOptions = listOf("06:00 AM", "07:00 AM", "08:30 AM", "12:30 PM", "05:30 PM", "07:00 PM", "10:00 PM")
    val dayOptions = listOf("Today", "Tomorrow", "Saturday", "Sunday")

    val estimatedKm = 12.5
    val estimatedMins = 25
    val estimatedFare = selectedCategory.baseFare + (estimatedKm * selectedCategory.perKmRate) + (estimatedMins * selectedCategory.perMinuteRate) + selectedCategory.bookingFee

    val destination = currentDestination ?: LocationPoint("JKIA Airport Terminal 1", "Airport North Rd, Nairobi", -1.3197, 36.8250)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .testTag("schedule_ride_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.EventNote, contentDescription = null, tint = ElectricViolet)
                        Text("Schedule Future Ride", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Text(
                    "Book a guaranteed driver in advance for flights, morning commutes, or appointments. We'll alert nearby top drivers before pickup.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )

                // Date Selector
                Text("Select Departure Day", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dayOptions) { day ->
                        val isSelected = day == selectedDayOption
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { selectedDayOption = day }
                        ) {
                            Text(
                                text = day,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Time Selector
                Text("Select Departure Time", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(timeOptions) { time ->
                        val isSelected = time == selectedTimeOption
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) ElectricViolet else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { selectedTimeOption = time }
                        ) {
                            Text(
                                text = time,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Route summary card
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.TripOrigin, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                            Column {
                                Text("Pickup Location", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(currentPickup.name, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                        Divider()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFD50000), modifier = Modifier.size(16.dp))
                            Column {
                                Text("Destination", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(destination.name, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Vehicle Category Selection
                Text("Select Ride Type", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vehicleCategories.take(3).forEach { cat ->
                        val isSelected = cat.id == selectedCategory.id
                        val catFare = cat.baseFare + (estimatedKm * cat.perKmRate) + (estimatedMins * cat.perMinuteRate) + cat.bookingFee
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) ElectricViolet.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, ElectricViolet) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCategory = cat }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(cat.iconEmoji, fontSize = 22.sp)
                                    Column {
                                        Text(cat.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("${cat.capacity} seats • ${cat.etaMinutes} min pickup guarantee", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text("KES %,.0f".format(catFare), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElectricViolet)
                            }
                        }
                    }
                }

                // Notes / Instructions
                OutlinedTextField(
                    value = specialNotes,
                    onValueChange = { specialNotes = it },
                    label = { Text("Special driver instructions (optional)") },
                    placeholder = { Text("e.g., Flight at 8:00 AM, 2 large suitcases") },
                    modifier = Modifier.fillMaxWidth().testTag("schedule_notes_input"),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 2
                )

                // Confirm Button
                Button(
                    onClick = {
                        isSubmitting = true
                        val scheduledEpoch = System.currentTimeMillis() + if (selectedDayOption == "Today") 3600000L * 4 else 86400000L
                        val dateTimeText = "$selectedDayOption at $selectedTimeOption"

                        repository.scheduleRide(
                            pickup = currentPickup,
                            destination = destination,
                            scheduledEpochMillis = scheduledEpoch,
                            scheduledDateTimeText = dateTimeText,
                            categoryId = selectedCategory.id,
                            categoryName = selectedCategory.name,
                            estimatedFare = estimatedFare,
                            estimatedDistanceKm = estimatedKm,
                            estimatedDurationMins = estimatedMins,
                            paymentMethod = PaymentMethod.MPESA,
                            specialNotes = specialNotes.ifBlank { null }
                        ) { success, _ ->
                            isSubmitting = false
                            onRideScheduled()
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_schedule_ride_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    enabled = !isSubmitting
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Confirm Scheduled Ride • KES %,.0f".format(estimatedFare), fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
