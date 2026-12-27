package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AppLanguage
import com.example.data.AppStrings
import com.example.data.INDIA_CITIES
import com.example.data.LotCategory
import com.example.data.ParkingLot
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.SortOption
import com.example.ui.components.ParkingCard
import com.example.ui.theme.Obsidian
import com.example.ui.theme.StatusAvailable
import com.google.android.gms.location.LocationServices

@Composable
fun HomeScreen(
    lotsState: UiState<List<ParkingLot>>,
    profile: UserProfile?,
    userLat: Double,
    userLng: Double,
    gpsActive: Boolean,
    searchQuery: String,
    selectedCity: String,
    selectedCategory: LotCategory?,
    evOnly: Boolean,
    sortOption: SortOption,
    language: AppLanguage,
    strings: AppStrings,
    darkTheme: Boolean,
    isAdmin: Boolean,
    onSearchChange: (String) -> Unit,
    onCommitSearch: (String) -> Unit,
    onCitySelect: (String) -> Unit,
    onCategorySelect: (LotCategory?) -> Unit,
    onToggleEv: () -> Unit,
    onSortSelect: (SortOption) -> Unit,
    onGpsUpdate: (Double, Double, Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onLotClick: (ParkingLot) -> Unit,
    onBookLot: (ParkingLot) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenMap: () -> Unit,
    onOpenSeedAdmin: () -> Unit
) {
    val context = LocalContext.current

    @SuppressLint("MissingPermission")
    fun fetchDeviceLocation() {
        try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    onGpsUpdate(location.latitude, location.longitude, true)
                    onShowMessage("Location updated via GPS")
                } else {
                    onShowMessage("Waiting for GPS signal; showing Mumbai BKC hub")
                }
            }.addOnFailureListener {
                onShowMessage("GPS unavailable right now")
            }
        } catch (_: Exception) {
            onShowMessage("Could not access device location")
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fine = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) {
            fetchDeviceLocation()
        } else {
            onShowMessage("Location permission denied — choose a city manually")
        }
    }

    fun requestGps() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchDeviceLocation()
        } else {
            locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    val favIds = profile?.favoriteLotIds.orEmpty()
    val recentSearches = profile?.recentSearches.orEmpty()

    val filteredLots = remember(lotsState, searchQuery, selectedCity, selectedCategory, evOnly, sortOption, userLat, userLng) {
        val raw = (lotsState as? UiState.Success)?.data.orEmpty()
        raw.filter { lot ->
            val matchesCity = selectedCity == "All India" || lot.city.equals(selectedCity, ignoreCase = true)
            val matchesCat = selectedCategory == null || lot.categoryEnum == selectedCategory
            val matchesEv = !evOnly || lot.evChargingAvailable
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                lot.name.contains(q, ignoreCase = true) ||
                lot.city.contains(q, ignoreCase = true) ||
                lot.address.contains(q, ignoreCase = true) ||
                lot.category.contains(q, ignoreCase = true)
            matchesCity && matchesCat && matchesEv && matchesQuery
        }.let { list ->
            when (sortOption) {
                SortOption.DISTANCE -> list.sortedBy { it.distanceKmFrom(userLat, userLng) }
                SortOption.PRICE -> list.sortedBy { it.carPricePerHour }
                SortOption.SLOTS -> list.sortedByDescending { it.availableSlots }
            }
        }
    }

    val totalOpenSlots = remember(filteredLots) {
        filteredLots.sumOf { it.availableSlots }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Sleek Monochrome Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            if (darkTheme) listOf(Color(0xFF06090D), Color(0xFF101720))
                            else listOf(Obsidian, Color(0xFF1B2430))
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(StatusAvailable)
                                )
                                Text(
                                    text = strings.appName.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusAvailable
                                )
                            }
                            Text(
                                text = "Hi, ${profile?.displayName?.substringBefore(" ")?.ifBlank { "Driver" } ?: "Driver"}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }

                        Surface(
                            onClick = { requestGps() },
                            shape = RoundedCornerShape(14.dp),
                            color = if (gpsActive) Color(0x3310B981) else Color(0x22FFFFFF),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (gpsActive) StatusAvailable else Color(0x33FFFFFF)
                            ),
                            modifier = Modifier.testTag("detect_gps_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.MyLocation,
                                    contentDescription = "Detect GPS location",
                                    tint = if (gpsActive) StatusAvailable else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (gpsActive) "GPS On" else strings.detectLocation,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                strings.searchPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF94A3B8)
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = StatusAvailable)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = Color(0xFF94A3B8))
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        onCommitSearch(selectedCity)
                                        onOpenMap()
                                    }
                                ) {
                                    Icon(Icons.Filled.LocationOn, contentDescription = "Open map", tint = Color.White)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF1A222E),
                            unfocusedContainerColor = Color(0xFF171E28),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = StatusAvailable,
                            unfocusedBorderColor = Color(0xFF2D3848),
                            cursorColor = StatusAvailable
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_input")
                    )

                    // Live Network Snapshot Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatBadge(
                            label = if (language == AppLanguage.HI) "स्थान" else "Hubs",
                            value = "${filteredLots.size}",
                            modifier = Modifier.weight(1f)
                        )
                        StatBadge(
                            label = if (language == AppLanguage.HI) "खाली स्लॉट" else "Open Slots",
                            value = "$totalOpenSlots",
                            accent = StatusAvailable,
                            modifier = Modifier.weight(1f)
                        )
                        StatBadge(
                            label = if (language == AppLanguage.HI) "शहर" else "Region",
                            value = if (selectedCity == "All India") "India" else selectedCity.substringBefore(" "),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // City quick selector
        item {
            Spacer(Modifier.height(14.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(INDIA_CITIES) { city ->
                    val selected = selectedCity.equals(city.name, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onCitySelect(city.name)
                            if (city.name != "All India" && !gpsActive) {
                                onGpsUpdate(city.latitude, city.longitude, false)
                            }
                        },
                        label = { Text(city.name, style = MaterialTheme.typography.labelLarge) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("city_chip_${city.name.replace(" ", "_").lowercase()}")
                    )
                }
            }
        }

        // Category filter row (Mall, Airport, Railway, Market, Hospital, Commercial)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = evOnly,
                        onClick = onToggleEv,
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = if (evOnly) Color.White else StatusAvailable,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("EV Charging") },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StatusAvailable,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                items(LotCategory.entries) { category ->
                    val active = selectedCategory == category
                    FilterChip(
                        selected = active,
                        onClick = { onCategorySelect(if (active) null else category) },
                        label = {
                            Text(if (language == AppLanguage.HI) category.labelHi else category.label)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        // Recent searches
        if (recentSearches.isNotEmpty() && searchQuery.isBlank()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            strings.recentSearches,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentSearches) { term ->
                            Surface(
                                onClick = { onSearchChange(term) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = term,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section Header + Sort Selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.nearbyParking,
                    style = MaterialTheme.typography.titleLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SortOption.entries.forEach { option ->
                        val active = sortOption == option
                        val lbl = when (option) {
                            SortOption.DISTANCE -> strings.sortDistance
                            SortOption.PRICE -> strings.sortPrice
                            SortOption.SLOTS -> strings.sortSlots
                        }
                        Surface(
                            onClick = { onSortSelect(option) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        when (lotsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = StatusAvailable)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Could not load parking locations: ${lotsState.message}",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (filteredLots.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Filled.DirectionsCar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (lotsState.data.isEmpty()) "No approved parking hubs yet"
                                else "No parking matches your filters",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (lotsState.data.isEmpty() && isAdmin)
                                    "Tap below to load verified India-wide hubs into Firestore."
                                else "Try clearing search or selecting All India.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (lotsState.data.isEmpty() && isAdmin) {
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    onClick = onOpenSeedAdmin,
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        "Seed India Parking Hubs",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    onClick = {
                                        onSearchChange("")
                                        onCitySelect("All India")
                                        onCategorySelect(null)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("Reset Filters", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredLots, key = { it.id }) { lot ->
                        ParkingCard(
                            lot = lot,
                            userLat = userLat,
                            userLng = userLng,
                            favorite = lot.id in favIds,
                            strings = strings,
                            darkTheme = darkTheme,
                            onClick = {
                                if (searchQuery.isNotBlank()) onCommitSearch(searchQuery)
                                onLotClick(lot)
                            },
                            onToggleFavorite = { onToggleFavorite(lot.id) },
                            onBookClick = { onBookLot(lot) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = Color.White
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x19FFFFFF))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = accent,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF94A3B8),
            maxLines = 1
        )
    }
}
