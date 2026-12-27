package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Roofing
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppStrings
import com.example.data.AvailabilitySource
import com.example.data.INDIA_CITIES
import com.example.data.MarkerStatus
import com.example.data.ParkingLot
import com.example.data.Review
import com.example.ui.components.InteractiveIndiaMap
import com.example.ui.components.MiniInfoPill
import com.example.ui.components.badgeColor
import com.example.ui.components.color
import com.example.ui.components.formatLastUpdated
import com.example.ui.components.openGoogleMapsNavigation
import com.example.ui.components.parkingImageRes
import com.example.ui.theme.StatusAvailable
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapExploreScreen(
    lots: List<ParkingLot>,
    selectedCity: String,
    initialSelectedLot: ParkingLot?,
    reviews: List<Review>,
    userLat: Double,
    userLng: Double,
    strings: AppStrings,
    darkTheme: Boolean,
    onCitySelect: (String) -> Unit,
    onLoadReviews: (String) -> Unit,
    onSubmitReview: (String, Int, String, () -> Unit) -> Unit,
    onBookLot: (ParkingLot) -> Unit,
    onClearInitialLot: () -> Unit
) {
    val context = LocalContext.current
    var activeLot by remember(initialSelectedLot, lots) {
        mutableStateOf(initialSelectedLot ?: lots.firstOrNull())
    }
    var showFullDetails by remember { mutableStateOf(initialSelectedLot != null) }

    LaunchedEffect(initialSelectedLot) {
        if (initialSelectedLot != null) {
            activeLot = initialSelectedLot
            showFullDetails = true
            onLoadReviews(initialSelectedLot.id)
            onClearInitialLot()
        }
    }

    val cityFilteredLots = remember(lots, selectedCity) {
        if (selectedCity == "All India") lots
        else lots.filter { it.city.equals(selectedCity, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        InteractiveIndiaMap(
            lots = cityFilteredLots,
            selectedLotId = activeLot?.id,
            selectedCity = selectedCity,
            userLat = userLat,
            userLng = userLng,
            darkTheme = darkTheme,
            onSelectLot = { lot ->
                activeLot = lot
                onLoadReviews(lot.id)
            },
            modifier = Modifier.fillMaxSize()
        )

        // Floating City Selector at Top
        LazyRow(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 56.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(INDIA_CITIES) { city ->
                val selected = city.name.equals(selectedCity, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { onCitySelect(city.name) },
                    label = { Text(city.name, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = if (darkTheme) Color(0xE60B0F14) else Color(0xF0FFFFFF),
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        // Bottom Interactive Marker Preview Card
        AnimatedVisibility(
            visible = activeLot != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 92.dp)
        ) {
            activeLot?.let { lot ->
                val statusColor = lot.markerStatus.color()
                val distKm = String.format(Locale.US, "%.1f km", lot.distanceKmFrom(userLat, userLng))
                val eta = lot.etaMinutesFrom(userLat, userLng)
                val fillFraction = if (lot.totalSlots > 0)
                    ((lot.totalSlots - lot.availableSlots).toFloat() / lot.totalSlots.toFloat()).coerceIn(0f, 1f)
                else 1f

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 12.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                    Text(
                                        text = "${lot.availableSlots}/${lot.totalSlots} ${strings.availableSlots} · ${lot.sourceEnum.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                }
                                Text(
                                    text = lot.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = lot.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { activeLot = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close marker preview")
                            }
                        }

                        LinearProgressIndicator(
                            progress = { fillFraction },
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniInfoPill(Icons.Filled.Directions, "$distKm · ${eta}m")
                                MiniInfoPill(Icons.Filled.Schedule, formatLastUpdated(lot.updatedAt))
                            }
                            Text(
                                text = "₹${lot.carPricePerHour}/hr",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openGoogleMapsNavigation(context, lot) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("map_directions_btn")
                            ) {
                                Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.directions, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    onLoadReviews(lot.id)
                                    showFullDetails = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Text("Details", maxLines = 1)
                            }
                            Button(
                                onClick = { onBookLot(lot) },
                                enabled = lot.availableSlots > 0,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .testTag("map_book_now_btn")
                            ) {
                                Text(
                                    if (lot.availableSlots > 0) strings.bookNow else strings.fullLabel,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Full Facility Detail Sheet (Hours, Vehicle Types, Alternatives, Reviews)
    if (showFullDetails && activeLot != null) {
        val lot = activeLot!!
        val alternatives = remember(lot, lots) {
            lots.filter { it.id != lot.id && it.availableSlots > 0 }
                .sortedBy { it.distanceKmFrom(lot.latitude, lot.longitude) }
                .take(3)
        }
        var reviewText by remember { mutableStateOf("") }
        var reviewStars by remember { mutableIntStateOf(5) }
        val previewPainter = if (LocalInspectionMode.current) painterResource(parkingImageRes(lot.imageKey)) else null

        ModalBottomSheet(onDismissRequest = { showFullDetails = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 8f)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    AsyncImage(
                        model = parkingImageRes(lot.imageKey),
                        contentDescription = lot.name,
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(lot.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(String.format(Locale.US, "%.1f", lot.rating), style = MaterialTheme.typography.titleMedium)
                    }
                }
                Text(lot.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                // Source Honesty Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(lot.sourceEnum.badgeColor().copy(alpha = 0.12f))
                        .border(1.dp, lot.sourceEnum.badgeColor().copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (lot.sourceEnum == AvailabilitySource.SENSOR_VERIFIED) Icons.Filled.Sensors else Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = lot.sourceEnum.badgeColor(),
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            "${lot.sourceEnum.label} Availability",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Last updated ${formatLastUpdated(lot.updatedAt)} · ${lot.availableSlots} of ${lot.totalSlots} slots open",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Prices & Hours
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailMetricCard("Car / SUV / EV", "₹${lot.carPricePerHour}/hr", Modifier.weight(1f))
                    DetailMetricCard("Bike / Scooter", "₹${lot.bikePricePerHour}/hr", Modifier.weight(1f))
                    DetailMetricCard("Hours", lot.openHours, Modifier.weight(1f))
                }

                // Amenities
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lot.evChargingAvailable) MiniInfoPill(Icons.Filled.Bolt, "EV Fast Charge", StatusAvailable)
                    if (lot.covered) MiniInfoPill(Icons.Filled.Roofing, "Covered")
                    if (lot.cctv) MiniInfoPill(Icons.Filled.Security, "24x7 CCTV")
                    if (lot.valet) MiniInfoPill(Icons.Filled.LocalParking, "Valet")
                }

                // Actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { openGoogleMapsNavigation(context, lot) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Navigate")
                    }
                    Button(
                        onClick = {
                            showFullDetails = false
                            onBookLot(lot)
                        },
                        enabled = lot.availableSlots > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).height(50.dp)
                    ) {
                        Text(if (lot.availableSlots > 0) strings.bookNow else "Currently Full")
                    }
                }

                // Alternatives when full or nearby comparison
                if (alternatives.isNotEmpty()) {
                    Text(
                        if (lot.markerStatus == MarkerStatus.FULL) "Available Nearby Alternatives" else "Other Nearby Options",
                        style = MaterialTheme.typography.titleMedium
                    )
                    alternatives.forEach { alt ->
                        Surface(
                            onClick = {
                                activeLot = alt
                                onLoadReviews(alt.id)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alt.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(
                                        "${alt.city} · ${alt.availableSlots} slots · ${String.format(Locale.US, "%.1f km", alt.distanceKmFrom(lot.latitude, lot.longitude))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("₹${alt.carPricePerHour}/hr", style = MaterialTheme.typography.titleSmall, color = StatusAvailable)
                            }
                        }
                    }
                }

                // Reviews section
                Text("Driver Reviews (${reviews.size})", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (star in 1..5) {
                        IconButton(onClick = { reviewStars = star }) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = "$star stars",
                                tint = if (star <= reviewStars) Color(0xFFFBBF24) else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = reviewText,
                    onValueChange = { reviewText = it },
                    placeholder = { Text("Share entry ease, lighting, safety...") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSubmitReview(lot.id, reviewStars, reviewText) {
                            reviewText = ""
                        }
                    },
                    enabled = reviewText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Post Review")
                }

                reviews.forEach { rev ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(rev.userName, style = MaterialTheme.typography.titleSmall)
                                Text("★ ${rev.rating}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFD97706))
                            }
                            Text(rev.comment, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(10.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
