package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.AppStrings
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.UiState
import com.example.ui.components.QrEntryPassCard
import com.example.ui.components.openGoogleMapsNavigationCoords
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusFull
import com.example.ui.theme.StatusLimited
import com.example.ui.theme.StatusUnverified

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingsScreen(
    bookingsState: UiState<List<Booking>>,
    language: AppLanguage,
    strings: AppStrings,
    onCancelBooking: (Booking) -> Unit,
    onExploreClick: () -> Unit
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var selectedBooking by remember { mutableStateOf<Booking?>(null) }
    var cancelTarget by remember { mutableStateOf<Booking?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(strings.navBookings, style = MaterialTheme.typography.headlineLarge)
            Text(
                "QR Entry Passes, Receipts & History",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TabRow(selectedTabIndex = tabIndex, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text(strings.activeBookings) })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text(strings.pastBookings) })
        }

        when (bookingsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = StatusAvailable)
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(bookingsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val filtered = bookingsState.data.filter { b ->
                    if (tabIndex == 0) b.statusEnum == BookingStatus.CONFIRMED || b.statusEnum == BookingStatus.CHECKED_IN
                    else b.statusEnum == BookingStatus.COMPLETED || b.statusEnum == BookingStatus.CANCELLED
                }
                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Filled.ConfirmationNumber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (tabIndex == 0) "No active reservations" else "No past bookings yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Book a verified parking bay to get an instant QR entry pass.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onExploreClick, shape = RoundedCornerShape(14.dp)) {
                            Text("Find Parking")
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 100.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { booking ->
                            BookingCard(
                                booking = booking,
                                language = language,
                                onClick = { selectedBooking = booking }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedBooking?.let { booking ->
        ModalBottomSheet(onDismissRequest = { selectedBooking = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (booking.statusEnum != BookingStatus.CANCELLED) {
                    QrEntryPassCard(
                        lotName = booking.lotName,
                        slotLabel = booking.slotLabel,
                        vehiclePlate = booking.vehiclePlate,
                        qrData = booking.qrCodeData,
                        arrivalInfo = "${booking.bookingDate} at ${booking.arrivalTime} · ${booking.durationHours}h"
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.digitalReceipt, style = MaterialTheme.typography.titleMedium)
                        ReceiptLine("Status", booking.statusEnum.label)
                        ReceiptLine("Vehicle", "${booking.vehicleTypeEnum.label} · ${booking.vehiclePlate}")
                        ReceiptLine("Location", booking.lotAddress)
                        ReceiptLine("Payment Ref", booking.paymentRef)
                        ReceiptLine("Payment", "${booking.paymentMethodEnum.label} (${booking.paymentStatusEnum.name})")
                        HorizontalDivider()
                        ReceiptLine("Parking (${booking.durationHours}h × ₹${booking.pricePerHour})", "₹${booking.durationHours * booking.pricePerHour}")
                        ReceiptLine("Platform Fee", "₹${booking.platformFee}")
                        ReceiptLine("GST (18%)", "₹${booking.gstAmount}")
                        ReceiptLine("Total", "₹${booking.totalAmount}", bold = true)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            openGoogleMapsNavigationCoords(context, 19.0760, 72.8777, "${booking.lotName}, ${booking.lotCity}")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.directions)
                    }
                    if (booking.statusEnum == BookingStatus.CONFIRMED) {
                        Button(
                            onClick = { cancelTarget = booking },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusFull),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("cancel_booking_btn")
                        ) {
                            Text(strings.cancelBooking, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel reservation?") },
            text = {
                Text("Free cancellation applies before check-in. Slot ${target.slotLabel} will be released immediately and ₹${target.totalAmount} will be marked refunded.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCancelBooking(target)
                        cancelTarget = null
                        selectedBooking = null
                    }
                ) {
                    Text("Confirm Cancel", color = StatusFull)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep Booking") }
            }
        )
    }
}

@Composable
private fun BookingCard(
    booking: Booking,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val statusColor = when (booking.statusEnum) {
        BookingStatus.CONFIRMED -> StatusAvailable
        BookingStatus.CHECKED_IN -> StatusUnverified
        BookingStatus.COMPLETED -> StatusLimited
        BookingStatus.CANCELLED -> StatusFull
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("booking_card_${booking.id}")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(statusColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.QrCode2, contentDescription = "QR Pass", tint = statusColor, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (language == AppLanguage.HI) booking.statusEnum.labelHi else booking.statusEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                    Text(
                        "₹${booking.totalAmount}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
                Text(booking.lotName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    "${booking.bookingDate} · ${booking.arrivalTime} (${booking.durationHours}h) · Slot ${booking.slotLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${booking.vehiclePlate} · ${booking.vehicleTypeEnum.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReceiptLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End
        )
    }
}
