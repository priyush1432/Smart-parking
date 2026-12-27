package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApprovalStatus
import com.example.data.AvailabilitySource
import com.example.data.Booking
import com.example.data.Complaint
import com.example.data.ComplaintStatus
import com.example.data.ParkingLot
import com.example.data.PlatformSettings
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusFull
import com.example.ui.theme.StatusLimited
import com.example.ui.theme.StatusUnverified
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    allLots: List<ParkingLot>,
    allBookings: List<Booking>,
    allComplaints: List<Complaint>,
    settings: PlatformSettings,
    onBack: () -> Unit,
    onSeedHubs: () -> Unit,
    onUpdateLotStatus: (String, ApprovalStatus, AvailabilitySource) -> Unit,
    onResolveComplaint: (String, ComplaintStatus) -> Unit,
    onUpdateCommission: (Double) -> Unit
) {
    BackHandler(onBack = onBack)

    var commissionSlider by remember(settings.commissionPercent) {
        mutableFloatStateOf(settings.commissionPercent.toFloat())
    }

    val totalVolume = remember(allBookings) {
        allBookings.filter { it.bookingStatus != "CANCELLED" }.sumOf { it.totalAmount }
    }
    val cityStats = remember(allLots) {
        allLots.groupBy { it.city }.map { (city, list) ->
            city to "${list.size} lots · ${list.sumOf { it.availableSlots }}/${list.sumOf { it.totalSlots }} free"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Super-Admin Console") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onSeedHubs) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = "Seed India parking hubs")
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
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminStatCard("Total Hubs", "${allLots.size}", StatusUnverified, Modifier.weight(1f))
                    AdminStatCard("Bookings", "${allBookings.size}", StatusAvailable, Modifier.weight(1f))
                    AdminStatCard("GMV", "₹$totalVolume", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }

            // Platform Commission Control
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Platform Commission", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${String.format(Locale.US, "%.1f", commissionSlider)}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusAvailable
                            )
                        }
                        Slider(
                            value = commissionSlider,
                            onValueChange = { commissionSlider = it },
                            valueRange = 0f..25f
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onUpdateCommission(commissionSlider.toDouble()) },
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Save Commission") }
                            OutlinedButton(
                                onClick = onSeedHubs,
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Seed India Hubs") }
                        }
                    }
                }
            }

            // City-wise Stats
            if (cityStats.isNotEmpty()) {
                item {
                    Text("City-wise Parking Stats", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(4.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            cityStats.forEach { (city, summary) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(city, style = MaterialTheme.typography.titleSmall)
                                    Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Lot Verification Queue
            item {
                Text("Parking Listings Approval (${allLots.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(allLots, key = { it.id }) { lot ->
                val color = when (lot.approvalEnum) {
                    ApprovalStatus.APPROVED -> StatusAvailable
                    ApprovalStatus.PENDING -> StatusLimited
                    ApprovalStatus.SUSPENDED -> StatusFull
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lot.name, style = MaterialTheme.typography.titleSmall)
                                Text("${lot.city} · ${lot.sourceEnum.label} · ${lot.availableSlots}/${lot.totalSlots}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(lot.approvalEnum.label, style = MaterialTheme.typography.labelSmall, color = color)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onUpdateLotStatus(lot.id, ApprovalStatus.APPROVED, AvailabilitySource.SENSOR_VERIFIED)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusAvailable),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Verify", color = Color.White) }
                            OutlinedButton(
                                onClick = {
                                    onUpdateLotStatus(lot.id, ApprovalStatus.SUSPENDED, lot.sourceEnum)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("Suspend", color = StatusFull) }
                        }
                    }
                }
            }

            // Complaints Queue
            if (allComplaints.isNotEmpty()) {
                item {
                    Text("Customer Complaints (${allComplaints.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(allComplaints, key = { it.id }) { ticket ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ticket.subject, style = MaterialTheme.typography.titleSmall)
                                Text(ticket.statusEnum.label, style = MaterialTheme.typography.labelSmall, color = StatusLimited)
                            }
                            Text(ticket.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (ticket.statusEnum != ComplaintStatus.RESOLVED) {
                                OutlinedButton(
                                    onClick = { onResolveComplaint(ticket.id, ComplaintStatus.RESOLVED) },
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text("Mark Resolved") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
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
