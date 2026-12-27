package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.data.AvailabilitySource
import com.example.data.MarkerStatus
import com.example.data.ParkingLot
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableDarkSoft
import com.example.ui.theme.StatusAvailableSoft
import com.example.ui.theme.StatusFull
import com.example.ui.theme.StatusFullDarkSoft
import com.example.ui.theme.StatusFullSoft
import com.example.ui.theme.StatusLimited
import com.example.ui.theme.StatusLimitedDarkSoft
import com.example.ui.theme.StatusLimitedSoft
import com.example.ui.theme.StatusUnverified
import com.example.ui.theme.StatusUnverifiedDarkSoft
import com.example.ui.theme.StatusUnverifiedSoft
import com.google.firebase.Timestamp

@DrawableRes
fun parkingImageRes(imageKey: String): Int = when (imageKey) {
    "ev" -> R.drawable.img_ev_hub
    "airport" -> R.drawable.img_airport_parking
    else -> R.drawable.img_hero_parking
}

fun MarkerStatus.color(): Color = when (this) {
    MarkerStatus.AVAILABLE -> StatusAvailable
    MarkerStatus.LIMITED -> StatusLimited
    MarkerStatus.FULL -> StatusFull
    MarkerStatus.UNVERIFIED -> StatusUnverified
}

fun MarkerStatus.softContainer(darkTheme: Boolean): Color = when (this) {
    MarkerStatus.AVAILABLE -> if (darkTheme) StatusAvailableDarkSoft else StatusAvailableSoft
    MarkerStatus.LIMITED -> if (darkTheme) StatusLimitedDarkSoft else StatusLimitedSoft
    MarkerStatus.FULL -> if (darkTheme) StatusFullDarkSoft else StatusFullSoft
    MarkerStatus.UNVERIFIED -> if (darkTheme) StatusUnverifiedDarkSoft else StatusUnverifiedSoft
}

fun AvailabilitySource.badgeColor(): Color = when (this) {
    AvailabilitySource.SENSOR_VERIFIED -> StatusAvailable
    AvailabilitySource.OPERATOR_REPORTED -> StatusLimited
    AvailabilitySource.UNVERIFIED -> StatusUnverified
}

fun formatLastUpdated(ts: Timestamp?): String {
    if (ts == null) return "Updating..."
    val now = System.currentTimeMillis()
    val time = ts.toDate().time
    return if (now - time < 45_000L) "Just now"
    else DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
}

fun openGoogleMapsNavigation(context: Context, lot: ParkingLot) {
    val gmmUri = Uri.parse("google.navigation:q=${lot.latitude},${lot.longitude}&mode=d")
    val mapIntent = Intent(Intent.ACTION_VIEW, gmmUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    try {
        context.startActivity(mapIntent)
    } catch (_: Exception) {
        val webUri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=${lot.latitude},${lot.longitude}&travelmode=driving"
        )
        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    }
}

fun openGoogleMapsNavigationCoords(context: Context, lat: Double, lng: Double, label: String) {
    val encoded = Uri.encode(label)
    val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng($encoded)")
    context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
}
