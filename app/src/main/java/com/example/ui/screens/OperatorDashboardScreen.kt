package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ApprovalStatus
import com.example.data.Booking
import com.example.data.INDIA_CITIES
import com.example.data.LotCategory
import com.example.data.ParkingLot
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusFull
import com.example.ui.theme.StatusLimited

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperatorDashboardScreen(
    ownerLots: List<ParkingLot>,
    ownerBookings: List<Booking>,
    onBack: () -> Unit,
    onAdjustSlots: (ParkingLot, Long) -> Unit,
    onVerifyQr: (String, List<Booking>) -> Unit,
    onRegisterLot: (
        name: String,
        city: String,
        category: LotCategory,
        address: String,
        lat: Double,
        lng: Double,
        totalSlots: Long,
        availableSlots: Long,
        bikePrice: Long,
        carPrice: Long,
        evCharging: Boolean,
        covered: Boolean,
        cctv: Boolean,
        valet: Boolean,
        openHours: String,
        onDone: () -> Unit
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var showCreateSheet by remember { mutableStateOf(false) }
    var qrInput by remember { mutableStateOf("") }

    val grossRevenue = remember(ownerBookings) {
        ownerBookings.filter { it.bookingStatus != "CANCELLED" }.sumOf { it.totalAmount }
    }
    val activeCheckIns = remember(ownerBookings) {
        ownerBookings.count { it.bookingStatus == "CONFIRMED" || it.bookingStatus == "CHECKED_IN" }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Operator Dashboard") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showCreateSheet = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Register parking lot")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Revenue & Operations Snapshot
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OperatorMetric("Gross Revenue", "₹$grossRevenue", StatusAvailable, Modifier.weight(1f))
                    OperatorMetric("Active Passes", "$activeCheckIns", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    OperatorMetric("My Listings", "${ownerLots.size}", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
            }

            // QR Entry Pass Scanner / Verifier
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = StatusAvailable)
                            Text("Verify Driver QR Entry Pass", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = qrInput,
                            onValueChange = { qrInput = it },
                            placeholder = { Text("Enter PSPA-... token from driver pass") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onVerifyQr(qrInput, ownerBookings)
                                qrInput = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Check In / Complete Pass")
                        }
                    }
                }
            }

            // My Registered Lots
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Managed Facilities", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { showCreateSheet = true }, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Lot")
                    }
                }
            }

            if (ownerLots.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Register your first parking facility. New listings remain Pending until verified by Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(ownerLots, key = { it.id }) { lot ->
                    val statusColor = when (lot.approvalEnum) {
                        ApprovalStatus.APPROVED -> StatusAvailable
                        ApprovalStatus.PENDING -> StatusLimited
                        ApprovalStatus.SUSPENDED -> StatusFull
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lot.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${lot.city} · ₹${lot.carPricePerHour}/hr Car · ₹${lot.bikePricePerHour}/hr Bike", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    lot.approvalEnum.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Live Available: ${lot.availableSlots} / ${lot.totalSlots}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(onClick = { onAdjustSlots(lot, -1L) }) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Decrease open slots")
                                    }
                                    IconButton(onClick = { onAdjustSlots(lot, 1L) }) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase open slots")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Bookings for Operator
            item {
                Text("Facility Bookings (${ownerBookings.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(ownerBookings.take(15), key = { it.id }) { b ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${b.vehiclePlate} · Slot ${b.slotLabel}", style = MaterialTheme.typography.titleSmall)
                            Text("${b.lotName} · ${b.qrCodeData}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("₹${b.totalAmount}", style = MaterialTheme.typography.titleSmall)
                            Text(b.statusEnum.label, style = MaterialTheme.typography.labelSmall, color = StatusAvailable)
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        var name by remember { mutableStateOf("") }
        var selectedCity by remember { mutableStateOf("Mumbai") }
        var category by remember { mutableStateOf(LotCategory.COMMERCIAL) }
        var address by remember { mutableStateOf("") }
        var capacity by remember { mutableStateOf("80") }
        var bikePrice by remember { mutableStateOf("20") }
        var carPrice by remember { mutableStateOf("60") }
        var openHours by remember { mutableStateOf("06:00 - 23:00") }
        var ev by remember { mutableStateOf(true) }
        var covered by remember { mutableStateOf(true) }
        var cctv by remember { mutableStateOf(true) }
        var valet by remember { mutableStateOf(false) }
        var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }

        val photoPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri -> pickedPhotoUri = uri }

        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Register Parking Facility", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Submitted listings go through Admin Verification before becoming publicly bookable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Zero-permission Photo Picker preview
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (pickedPhotoUri != null) "Photo Selected (Change)" else "Attach Facility Photo")
                }
                if (pickedPhotoUri != null) {
                    AsyncImage(
                        model = pickedPhotoUri,
                        contentDescription = "Selected facility preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }

                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Parking Name") }, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(INDIA_CITIES.drop(1)) { c ->
                        FilterChip(selected = selectedCity == c.name, onClick = { selectedCity = c.name }, label = { Text(c.name) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LotCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Complete Address") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = capacity, onValueChange = { capacity = it.filter(Char::isDigit) }, label = { Text("Total Slots") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bikePrice, onValueChange = { bikePrice = it.filter(Char::isDigit) }, label = { Text("Bike ₹/hr") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = carPrice, onValueChange = { carPrice = it.filter(Char::isDigit) }, label = { Text("Car ₹/hr") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = openHours, onValueChange = { openHours = it }, label = { Text("Operating Hours") }, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(ev, { ev = it }); Text("EV") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(covered, { covered = it }); Text("Covered") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(cctv, { cctv = it }); Text("CCTV") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(valet, { valet = it }); Text("Valet") }
                }

                Button(
                    onClick = {
                        val anchor = INDIA_CITIES.firstOrNull { it.name == selectedCity } ?: INDIA_CITIES[1]
                        val cap = capacity.toLongOrNull()?.coerceIn(1L, 5000L) ?: 80L
                        onRegisterLot(
                            name, selectedCity, category, address,
                            anchor.latitude, anchor.longitude, cap, cap,
                            bikePrice.toLongOrNull() ?: 20L,
                            carPrice.toLongOrNull() ?: 60L,
                            ev, covered, cctv, valet, openHours
                        ) { showCreateSheet = false }
                    },
                    enabled = name.trim().length >= 2 && address.trim().length >= 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("Submit for Admin Approval")
                }
            }
        }
    }
}

@Composable
private fun OperatorMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = color, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
