package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppStrings
import com.example.data.Booking
import com.example.data.ParkingLot
import com.example.data.PaymentMethod
import com.example.data.Vehicle
import com.example.data.VehicleType
import com.example.ui.components.QrEntryPassCard
import com.example.ui.components.openGoogleMapsNavigation
import com.example.ui.theme.StatusAvailable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingFlowSheet(
    lot: ParkingLot,
    vehicles: List<Vehicle>,
    isBusy: Boolean,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirmBooking: (
        vehicleId: String,
        plate: String,
        type: VehicleType,
        date: String,
        arrivalTime: String,
        durationHours: Int,
        paymentMethod: PaymentMethod,
        onConfirmed: (Booking) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val defaultVehicle = vehicles.firstOrNull { it.primary } ?: vehicles.firstOrNull()
    var selectedType by remember { mutableStateOf(defaultVehicle?.typeEnum ?: VehicleType.CAR) }
    var plateInput by remember { mutableStateOf(defaultVehicle?.plateNumber ?: "") }
    var selectedVehicleId by remember { mutableStateOf(defaultVehicle?.id ?: "") }
    var dateInput by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var arrivalInput by remember { mutableStateOf("14:00") }
    var durationHours by remember { mutableIntStateOf(2) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var confirmedBooking by remember { mutableStateOf<Booking?>(null) }

    val hourlyRate = lot.priceFor(selectedType)
    val baseAmount = hourlyRate * durationHours
    val platformFee = 10
    val gstAmount = ((baseAmount + platformFee) * 0.18).roundToLong().toInt()
    val totalAmount = baseAmount + platformFee + gstAmount

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val done = confirmedBooking
            if (done != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusAvailable, modifier = Modifier.size(28.dp))
                    Column {
                        Text("Booking Confirmed!", style = MaterialTheme.typography.headlineMedium)
                        Text("Receipt #${done.paymentRef}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                QrEntryPassCard(
                    lotName = done.lotName,
                    slotLabel = done.slotLabel,
                    vehiclePlate = done.vehiclePlate,
                    qrData = done.qrCodeData,
                    arrivalInfo = "${done.bookingDate} at ${done.arrivalTime} · ${done.durationHours}h (${done.vehicleType})"
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.digitalReceipt, style = MaterialTheme.typography.titleSmall)
                        BillRow("Payment Method", done.paymentMethodEnum.label)
                        BillRow("Base (${done.durationHours}h × ₹${done.pricePerHour})", "₹${done.durationHours * done.pricePerHour}")
                        BillRow("Platform Fee", "₹${done.platformFee}")
                        BillRow("GST (18%)", "₹${done.gstAmount}")
                        HorizontalDivider()
                        BillRow("Total Paid", "₹${done.totalAmount}", bold = true)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { openGoogleMapsNavigation(context, lot) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.directions)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("Done")
                    }
                }
            } else {
                Column {
                    Text(lot.name, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${lot.city} · ${lot.availableSlots}/${lot.totalSlots} slots open (${lot.sourceEnum.label})",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAvailable
                    )
                }

                // Saved Vehicle Quick Select
                if (vehicles.isNotEmpty()) {
                    Text("Saved Vehicles", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vehicles) { v ->
                            FilterChip(
                                selected = selectedVehicleId == v.id,
                                onClick = {
                                    selectedVehicleId = v.id
                                    plateInput = v.plateNumber
                                    selectedType = v.typeEnum
                                },
                                label = { Text("${v.label} · ${v.plateNumber}") }
                            )
                        }
                    }
                }

                Text("Vehicle Type", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VehicleType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            modifier = Modifier.testTag("veh_type_${type.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = plateInput,
                    onValueChange = { plateInput = it.uppercase(Locale.ROOT) },
                    label = { Text("Vehicle Registration Number") },
                    placeholder = { Text("MH 02 AB 1234") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("booking_plate_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dateInput,
                        onValueChange = { dateInput = it },
                        label = { Text("Date") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = arrivalInput,
                        onValueChange = { arrivalInput = it },
                        label = { Text("Arrival Time") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Duration Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Duration", style = MaterialTheme.typography.titleSmall)
                        Text("$durationHours hr${if (durationHours > 1) "s" else ""}", style = MaterialTheme.typography.titleMedium, color = StatusAvailable)
                    }
                    Slider(
                        value = durationHours.toFloat(),
                        onValueChange = { durationHours = it.toInt().coerceIn(1, 24) },
                        valueRange = 1f..24f,
                        steps = 22
                    )
                }

                // Payment Methods (Razorpay-style Sandbox Verification Notice)
                Text("Payment Method (India)", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { method ->
                        val selected = paymentMethod == method
                        val icon = when (method) {
                            PaymentMethod.UPI -> Icons.Filled.QrCode2
                            PaymentMethod.NET_BANKING -> Icons.Filled.AccountBalance
                            else -> Icons.Filled.CreditCard
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) StatusAvailable.copy(alpha = 0.1f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) StatusAvailable else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { paymentMethod = method }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = if (selected) StatusAvailable else MaterialTheme.colorScheme.onSurfaceVariant)
                                Column {
                                    Text(method.label, style = MaterialTheme.typography.titleSmall)
                                    Text(method.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (selected) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusAvailable, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                // Bill Breakdown
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BillRow("Parking ($durationHours hr × ₹$hourlyRate)", "₹$baseAmount")
                        BillRow("Platform Fee", "₹$platformFee")
                        BillRow("GST (18%)", "₹$gstAmount")
                        HorizontalDivider()
                        BillRow("Total Payable", "₹$totalAmount", bold = true)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Text(
                        "Sandbox payment verification locks your slot atomically via Firestore transaction. Free cancellation before check-in.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        onConfirmBooking(
                            selectedVehicleId,
                            plateInput.ifBlank { "MH 01 PA 0001" },
                            selectedType,
                            dateInput,
                            arrivalInput,
                            durationHours,
                            paymentMethod
                        ) { booking ->
                            confirmedBooking = booking
                        }
                    },
                    enabled = !isBusy && lot.availableSlots > 0,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_and_pay_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("${strings.confirmAndPay} · ₹$totalAmount", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

@Composable
private fun BillRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold) else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
