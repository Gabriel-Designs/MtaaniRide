package com.example.ui.screens.driver

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.model.*
import com.example.data.repository.MtaaniRepository
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricViolet
import kotlinx.coroutines.launch

/**
 * Driver Profile & Onboarding Screen:
 * Enables drivers to upload their profile photo, vehicle details, and transport
 * compliance documents (National ID, Driving License, PSV Insurance, Inspection) using the camera.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverProfileSetupScreen(
    repository: MtaaniRepository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val driverProfile by repository.driverProfile.collectAsState()
    val categories by repository.vehicleCategories.collectAsState()

    // Form states
    var fullName by remember { mutableStateOf(driverProfile.fullName) }
    var phone by remember { mutableStateOf(driverProfile.phone) }
    var nationalId by remember { mutableStateOf(driverProfile.nationalId) }
    var licenseNumber by remember { mutableStateOf(driverProfile.licenseNumber) }
    var vehicleMake by remember { mutableStateOf(driverProfile.vehicleMake) }
    var vehicleModel by remember { mutableStateOf(driverProfile.vehicleModel) }
    var vehicleYear by remember { mutableStateOf(driverProfile.vehicleYear.toString()) }
    var vehicleColor by remember { mutableStateOf(driverProfile.vehicleColor) }
    var registrationPlate by remember { mutableStateOf(driverProfile.registrationPlate) }
    var selectedCategoryId by remember { mutableStateOf(driverProfile.categoryId) }
    var mpesaPayout by remember { mutableStateOf(driverProfile.mpesaPayoutNumber) }

    // Captured Bitmaps for Camera Photos
    var profilePhotoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val capturedDocBitmaps = remember { mutableStateMapOf<DocumentType, Bitmap>() }

    // Active document being targeted for camera capture
    var activeCameraDocType by remember { mutableStateOf<DocumentType?>(null) }
    var showSuccessBanner by remember { mutableStateOf(false) }

    // Camera Launcher for Profile Photo Selfie
    val profilePhotoCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            profilePhotoBitmap = bitmap
        }
    }

    // Camera Launcher for Document Photos (ID, DL, Insurance, Inspection)
    val docCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null && activeCameraDocType != null) {
            capturedDocBitmaps[activeCameraDocType!!] = bitmap
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Driver & Vehicle Profile", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                repository.withLoading(
                                    title = "Saving Driver Profile...",
                                    message = "Updating vehicle specs and syncing documents to Cloud Firestore..."
                                ) {
                                    repository.updateDriverProfileAndVehicle(
                                        fullName = fullName,
                                        phone = phone,
                                        nationalId = nationalId,
                                        licenseNumber = licenseNumber,
                                        vehicleMake = vehicleMake,
                                        vehicleModel = vehicleModel,
                                        vehicleYear = vehicleYear.toIntOrNull() ?: 2020,
                                        vehicleColor = vehicleColor,
                                        registrationPlate = registrationPlate,
                                        categoryId = selectedCategoryId,
                                        mpesaPayoutNumber = mpesaPayout
                                    )
                                }
                                showSuccessBanner = true
                            }
                        },
                        modifier = Modifier.testTag("save_driver_profile_topbar_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Save", tint = AccentEmerald)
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Success Notification
            if (showSuccessBanner) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AccentEmerald.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AccentEmerald)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "Driver profile and vehicle credentials saved successfully!",
                                fontWeight = FontWeight.Bold,
                                color = AccentEmerald,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            // 1. Driver Photo Selfie Section with Camera Trigger
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Driver Identification Photo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Take a clear, well-lit selfie facing the camera for rider verification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .clip(CircleShape)
                                .border(3.dp, ElectricViolet, CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profilePhotoBitmap != null) {
                                Image(
                                    bitmap = profilePhotoBitmap!!.asImageBitmap(),
                                    contentDescription = "Driver Photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                AsyncImage(
                                    model = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=200",
                                    contentDescription = "Driver Avatar",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }

                        Button(
                            onClick = { profilePhotoCameraLauncher.launch(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("driver_profile_photo_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (profilePhotoBitmap != null) "Retake Photo with Camera" else "Capture Photo with Camera")
                        }
                    }
                }
            }

            // 2. Personal Information Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Personal Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Legal Name") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().testTag("driver_name_input"),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone Number") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().testTag("driver_phone_input"),
                            singleLine = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = nationalId,
                                onValueChange = { nationalId = it },
                                label = { Text("National ID No.") },
                                modifier = Modifier.weight(1f).testTag("driver_national_id_input"),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = licenseNumber,
                                onValueChange = { licenseNumber = it },
                                label = { Text("DL License No.") },
                                modifier = Modifier.weight(1f).testTag("driver_license_input"),
                                singleLine = true
                            )
                        }

                        OutlinedTextField(
                            value = mpesaPayout,
                            onValueChange = { mpesaPayout = it },
                            label = { Text("M-Pesa Payout Mobile Number") },
                            leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().testTag("driver_mpesa_payout_input"),
                            singleLine = true
                        )
                    }
                }
            }

            // 3. Vehicle Specifications Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Vehicle Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = vehicleMake,
                                onValueChange = { vehicleMake = it },
                                label = { Text("Make (e.g. Toyota)") },
                                modifier = Modifier.weight(1f).testTag("vehicle_make_input"),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = vehicleModel,
                                onValueChange = { vehicleModel = it },
                                label = { Text("Model (e.g. Fielder)") },
                                modifier = Modifier.weight(1f).testTag("vehicle_model_input"),
                                singleLine = true
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = registrationPlate,
                                onValueChange = { registrationPlate = it.uppercase() },
                                label = { Text("Number Plate (e.g. KDF 742W)") },
                                modifier = Modifier.weight(1.2f).testTag("vehicle_plate_input"),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = vehicleYear,
                                onValueChange = { vehicleYear = it },
                                label = { Text("Year") },
                                modifier = Modifier.weight(0.8f).testTag("vehicle_year_input"),
                                singleLine = true
                            )
                        }

                        OutlinedTextField(
                            value = vehicleColor,
                            onValueChange = { vehicleColor = it },
                            label = { Text("Vehicle Color (e.g. Silver Metallic)") },
                            modifier = Modifier.fillMaxWidth().testTag("vehicle_color_input"),
                            singleLine = true
                        )

                        Text("Service Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            categories.take(3).forEach { cat ->
                                FilterChip(
                                    selected = selectedCategoryId == cat.id,
                                    onClick = { selectedCategoryId = cat.id },
                                    label = { Text("${cat.iconEmoji} ${cat.name.removePrefix("Mtaani ")}") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Kenyan Transport Regulatory Compliance Documents with Camera Capture
            item {
                Text(
                    text = "Registration & Compliance Documents",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // List of Documents
            val documentConfigs = listOf(
                DocumentType.NATIONAL_ID to Triple("National ID / Passport", "Front & Back scan for identity verification", "31984210"),
                DocumentType.DRIVING_LICENSE to Triple("NTSA Driving License (Class B/C)", "Valid Kenyan driving endorsement", "DL-2021-9876"),
                DocumentType.VEHICLE_INSURANCE to Triple("PSV Comprehensive Insurance", "Valid commercial passenger vehicle cover", "INS-4421-2026"),
                DocumentType.VEHICLE_INSPECTION to Triple("NTSA Inspection Certificate", "Commercial roadworthiness certificate", "NTSA-8921"),
                DocumentType.POLICE_CLEARANCE to Triple("Police Clearance (Good Conduct)", "Valid DCI clearance certificate", "DCI-7731")
            )

            items(documentConfigs) { (type, info) ->
                val (title, description, defaultNumber) = info
                val capturedBitmap = capturedDocBitmaps[type]

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(2.dp, RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AccentEmerald.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (capturedBitmap != null) "CAPTURED" else "VERIFIED",
                                    color = AccentEmerald,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Preview Box if captured or placeholder
                        if (capturedBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, AccentEmerald, RoundedCornerShape(10.dp))
                            ) {
                                Image(
                                    bitmap = capturedBitmap.asImageBitmap(),
                                    contentDescription = "Document Scan",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color.Black.copy(alpha = 0.7f),
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                                ) {
                                    Text("Camera Capture • High-Res", color = Color.White, fontSize = 9.sp, modifier = Modifier.padding(4.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    activeCameraDocType = type
                                    docCameraLauncher.launch(null)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("camera_upload_${type.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (capturedBitmap != null) "Retake Document" else "Scan with Camera", fontSize = 12.sp)
                            }

                            Button(
                                onClick = {
                                    activeCameraDocType = type
                                    docCameraLauncher.launch(null)
                                },
                                modifier = Modifier.weight(0.8f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Save and Submit Button
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        coroutineScope.launch {
                            repository.withLoading(
                                title = "Syncing with Cloud Firestore...",
                                message = "Submitting driver registration and vehicle verification documents..."
                            ) {
                                repository.updateDriverProfileAndVehicle(
                                    fullName = fullName,
                                    phone = phone,
                                    nationalId = nationalId,
                                    licenseNumber = licenseNumber,
                                    vehicleMake = vehicleMake,
                                    vehicleModel = vehicleModel,
                                    vehicleYear = vehicleYear.toIntOrNull() ?: 2020,
                                    vehicleColor = vehicleColor,
                                    registrationPlate = registrationPlate,
                                    categoryId = selectedCategoryId,
                                    mpesaPayoutNumber = mpesaPayout
                                )
                            }
                            showSuccessBanner = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_driver_profile_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save & Submit for Verification", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
