package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ParkingLot
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusFull
import com.example.ui.theme.StatusLimited
import com.example.ui.theme.StatusUnverified
import kotlin.math.roundToInt

/**
 * High-precision interactive pan/zoom India parking map with real lat/lng projection,
 * arterial corridor geometry, GPS beacon, and color-coded availability markers:
 * Green = Available, Orange = Limited, Red = Full, Blue = Unverified.
 */
@Composable
fun InteractiveIndiaMap(
    lots: List<ParkingLot>,
    selectedLotId: String?,
    selectedCity: String,
    userLat: Double,
    userLng: Double,
    onSelectLot: (ParkingLot) -> Unit,
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    // Bounding box depending on selected city or All India
    val bounds = remember(selectedCity, lots) {
        val cityLots = if (selectedCity == "All India") lots else lots.filter { it.city.equals(selectedCity, ignoreCase = true) }
        if (cityLots.size >= 2) {
            val minLat = cityLots.minOf { it.latitude }
            val maxLat = cityLots.maxOf { it.latitude }
            val minLng = cityLots.minOf { it.longitude }
            val maxLng = cityLots.maxOf { it.longitude }
            val latPad = ((maxLat - minLat) * 0.28).coerceAtLeast(if (selectedCity == "All India") 2.2 else 0.04)
            val lngPad = ((maxLng - minLng) * 0.28).coerceAtLeast(if (selectedCity == "All India") 2.2 else 0.04)
            floatArrayOf((minLat - latPad).toFloat(), (maxLat + latPad).toFloat(), (minLng - lngPad).toFloat(), (maxLng + lngPad).toFloat())
        } else if (cityLots.size == 1) {
            val c = cityLots.first()
            floatArrayOf((c.latitude - 0.06).toFloat(), (c.latitude + 0.06).toFloat(), (c.longitude - 0.06).toFloat(), (c.longitude + 0.06).toFloat())
        } else {
            // India bounding box
            floatArrayOf(7.8f, 32.5f, 68.0f, 92.0f)
        }
    }

    var scale by remember(selectedCity) { mutableFloatStateOf(1f) }
    var panOffset by remember(selectedCity) { mutableStateOf(Offset.Zero) }

    val mapBgTop = if (darkTheme) Color(0xFF0E141B) else Color(0xFFEAF0F6)
    val mapBgBottom = if (darkTheme) Color(0xFF151E28) else Color(0xFFDCE6F0)
    val roadColor = if (darkTheme) Color(0xFF243242) else Color(0xFFFFFFFF)
    val gridColor = if (darkTheme) Color(0xFF1B2633) else Color(0xFFCFDCE9)
    val silhouetteFill = if (darkTheme) Color(0xFF1A2430) else Color(0xFFF6F9FC)

    BoxWithConstraints(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(mapBgTop, mapBgBottom)))
            .pointerInput(selectedCity) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.85f, 3.2f)
                    panOffset = Offset(
                        x = (panOffset.x + pan.x).coerceIn(-450f, 450f),
                        y = (panOffset.y + pan.y).coerceIn(-450f, 450f)
                    )
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        fun project(lat: Double, lng: Double): Offset {
            val minLat = bounds[0]
            val maxLat = bounds[1]
            val minLng = bounds[2]
            val maxLng = bounds[3]
            val nx = ((lng.toFloat() - minLng) / (maxLng - minLng).coerceAtLeast(0.01f))
            val ny = 1f - ((lat.toFloat() - minLat) / (maxLat - minLat).coerceAtLeast(0.01f))
            val cx = widthPx / 2f
            val cy = heightPx / 2f
            return Offset(
                x = cx + (nx * widthPx - cx) * scale + panOffset.x,
                y = cy + (ny * heightPx - cy) * scale + panOffset.y
            )
        }

        // Vector map background (subtle India silhouette for All India, arterial road grid for city view)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 64.dp.toPx()
            var gx = 0f
            while (gx < size.width) {
                drawLine(gridColor.copy(alpha = 0.55f), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += step
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(gridColor.copy(alpha = 0.55f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += step
            }

            if (selectedCity == "All India") {
                val indiaPolygon = listOf(
                    32.0 to 74.5, 30.2 to 77.8, 28.5 to 79.5, 27.0 to 84.5, 26.8 to 88.2,
                    24.5 to 89.2, 22.0 to 88.8, 20.0 to 86.2, 16.5 to 81.8, 13.0 to 80.3,
                    9.8 to 78.2, 8.1 to 77.5, 10.5 to 75.8, 15.0 to 73.9, 19.0 to 72.7,
                    22.5 to 69.2, 24.5 to 69.8, 27.5 to 70.6, 30.0 to 73.5
                )
                val path = Path()
                indiaPolygon.forEachIndexed { idx, (lat, lng) ->
                    val pt = project(lat, lng)
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                path.close()
                drawPath(path, silhouetteFill)
                drawPath(path, gridColor.copy(alpha = 0.9f), style = Stroke(width = 3f))

                // Golden Quadrilateral arterial highway connectors
                val del = project(28.6139, 77.2090)
                val mum = project(19.0760, 72.8777)
                val chn = project(13.0827, 80.2707)
                val kol = project(22.5726, 88.3639)
                val blr = project(12.9716, 77.5946)
                val hyd = project(17.3850, 78.4867)
                val highwayStroke = if (darkTheme) Color(0xFF2F4359) else Color(0xFFFFFFFF)
                listOf(del to mum, mum to blr, blr to chn, chn to kol, kol to del, del to hyd, hyd to blr, mum to hyd)
                    .forEach { (a, b) ->
                        drawLine(highwayStroke.copy(alpha = 0.8f), a, b, strokeWidth = 5f, cap = StrokeCap.Round)
                    }
            } else {
                // Stylized city arterial avenues
                for (i in 1..4) {
                    val y = size.height * i / 5f
                    drawLine(roadColor, Offset(0f, y - 16f), Offset(size.width, y + 18f), strokeWidth = if (i == 2) 10f else 5f)
                    val x = size.width * i / 5f
                    drawLine(roadColor, Offset(x + 12f, 0f), Offset(x - 14f, size.height), strokeWidth = if (i == 3) 10f else 5f)
                }
            }

            // Pulsing user GPS location beacon
            val gpsPt = project(userLat, userLng)
            if (gpsPt.x in -40f..(size.width + 40f) && gpsPt.y in -40f..(size.height + 40f)) {
                drawCircle(StatusUnverified.copy(alpha = 0.22f), radius = 26f, center = gpsPt)
                drawCircle(Color.White, radius = 11f, center = gpsPt)
                drawCircle(StatusUnverified, radius = 7.5f, center = gpsPt)
            }
        }

        // Interactive clickable Parking Pins
        lots.forEach { lot ->
            val pt = project(lot.latitude, lot.longitude)
            if (pt.x in -30f..(widthPx + 30f) && pt.y in -30f..(heightPx + 30f)) {
                val isSelected = lot.id == selectedLotId
                val pinColor = lot.markerStatus.color()
                Box(
                    modifier = Modifier
                        .offset { IntOffset((pt.x - 36f).roundToInt(), (pt.y - 36f).roundToInt()) }
                        .testTag("map_pin_${lot.id}")
                        .clickable { onSelectLot(lot) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .shadow(if (isSelected) 10.dp else 4.dp, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) Color(0xFF0B0F14) else pinColor)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.5.dp,
                                    color = if (isSelected) pinColor else Color.White,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = if (isSelected) 10.dp else 8.dp, vertical = if (isSelected) 6.dp else 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "₹${lot.carPricePerHour}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isSelected) 12.sp else 11.sp
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) pinColor else Color.White)
                                .border(1.5.dp, pinColor, CircleShape)
                        )
                    }
                }
            }
        }

        // Color legend pill in bottom-left
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (darkTheme) Color(0xD90B0F14) else Color(0xE6FFFFFF))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(StatusAvailable, "Open")
            LegendDot(StatusLimited, "Low")
            LegendDot(StatusFull, "Full")
            LegendDot(StatusUnverified, "Unver.")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
