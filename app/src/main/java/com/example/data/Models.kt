package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

const val BOOTSTRAPPED_ADMIN_EMAIL = "priyushmahale143@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppLanguage(val code: String, val label: String) {
    EN("EN", "English"),
    HI("HI", "हिन्दी");

    companion object {
        fun fromRaw(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) } ?: EN
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class VehicleType(val label: String, val labelHi: String, val usesBikeRate: Boolean) {
    BIKE("Bike", "बाइक", true),
    SCOOTER("Scooter", "स्कूटर", true),
    CAR("Car", "कार", false),
    SUV("SUV", "एसयूवी", false),
    EV("EV", "ईवी", false);

    companion object {
        fun fromRaw(raw: String?): VehicleType =
            entries.firstOrNull { it.name == raw } ?: CAR
    }
}

enum class LotCategory(val label: String, val labelHi: String) {
    MALL("Mall", "मॉल"),
    AIRPORT("Airport", "एयरपोर्ट"),
    RAILWAY("Railway", "रेलवे स्टेशन"),
    MARKET("Market", "बाज़ार"),
    HOSPITAL("Hospital", "अस्पताल"),
    COMMERCIAL("Commercial", "कमर्शियल"),
    PUBLIC("Public", "सार्वजनिक");

    companion object {
        fun fromRaw(raw: String?): LotCategory =
            entries.firstOrNull { it.name == raw } ?: COMMERCIAL
    }
}

enum class AvailabilitySource(val label: String, val labelHi: String) {
    SENSOR_VERIFIED("Sensor Verified", "सेंसर सत्यापित"),
    OPERATOR_REPORTED("Operator Reported", "ऑपरेटर अपडेट"),
    UNVERIFIED("Unverified", "असत्यापित");

    companion object {
        fun fromRaw(raw: String?): AvailabilitySource =
            entries.firstOrNull { it.name == raw } ?: OPERATOR_REPORTED
    }
}

enum class ApprovalStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val label: String, val subtitle: String) {
    UPI("UPI", "GPay, PhonePe, Paytm, BHIM"),
    CREDIT_CARD("Credit Card", "Visa, Mastercard, RuPay"),
    DEBIT_CARD("Debit Card", "All Indian Banks"),
    NET_BANKING("Net Banking", "HDFC, ICICI, SBI, Axis");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class PaymentStatus {
    PAID, PENDING, REFUNDED;

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class BookingStatus(val label: String, val labelHi: String) {
    CONFIRMED("Confirmed", "कन्फर्म"),
    CHECKED_IN("Checked In", "पार्क किया गया"),
    COMPLETED("Completed", "पूर्ण"),
    CANCELLED("Cancelled", "रद्द");

    companion object {
        fun fromRaw(raw: String?): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: CONFIRMED
    }
}

enum class ComplaintStatus(val label: String) {
    OPEN("Open"),
    IN_REVIEW("In Review"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): ComplaintStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class MarkerStatus {
    AVAILABLE, // Green
    LIMITED,   // Orange
    FULL,      // Red
    UNVERIFIED // Blue
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val phone: String? = null,
    val preferredLanguage: String = "EN",
    val favoriteLotIds: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Vehicle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plateNumber: String = "",
    val vehicleType: String = "CAR",
    val label: String = "",
    val primary: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: VehicleType get() = VehicleType.fromRaw(vehicleType)
}

@Keep
@IgnoreExtraProperties
data class ParkingLot(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val city: String = "",
    val category: String = "COMMERCIAL",
    val address: String = "",
    val latitude: Double = 19.0653,
    val longitude: Double = 72.8687,
    val totalSlots: Long = 0L,
    val availableSlots: Long = 0L,
    val bikePricePerHour: Long = 0L,
    val carPricePerHour: Long = 0L,
    val evChargingAvailable: Boolean = false,
    val covered: Boolean = false,
    val cctv: Boolean = false,
    val valet: Boolean = false,
    val vehicleTypes: List<String> = listOf("BIKE", "SCOOTER", "CAR", "SUV"),
    val openHours: String = "24 Hours",
    val availabilitySource: String = "OPERATOR_REPORTED",
    val approvalStatus: String = "PENDING",
    val rating: Double = 4.5,
    val reviewCount: Long = 0L,
    val imageKey: String = "hero",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: LotCategory get() = LotCategory.fromRaw(category)
    val sourceEnum: AvailabilitySource get() = AvailabilitySource.fromRaw(availabilitySource)
    val approvalEnum: ApprovalStatus get() = ApprovalStatus.fromRaw(approvalStatus)

    val markerStatus: MarkerStatus
        get() = when {
            sourceEnum == AvailabilitySource.UNVERIFIED -> MarkerStatus.UNVERIFIED
            availableSlots <= 0L -> MarkerStatus.FULL
            totalSlots > 0L && (availableSlots.toDouble() / totalSlots.toDouble()) <= 0.22 -> MarkerStatus.LIMITED
            else -> MarkerStatus.AVAILABLE
        }

    fun priceFor(vehicleType: VehicleType): Int =
        if (vehicleType.usesBikeRate) bikePricePerHour.toInt() else carPricePerHour.toInt()

    fun distanceKmFrom(lat: Double, lng: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(latitude - lat)
        val dLng = Math.toRadians(longitude - lng)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(latitude)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun etaMinutesFrom(lat: Double, lng: Double): Int {
        val km = distanceKmFrom(lat, lng)
        return (km / 0.42).roundToInt().coerceAtLeast(2) // ~25 km/h Indian urban speed
    }
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lotId: String = "",
    val lotName: String = "",
    val lotCity: String = "",
    val lotAddress: String = "",
    val lotOwnerId: String = "",
    val vehicleId: String = "",
    val vehiclePlate: String = "",
    val vehicleType: String = "CAR",
    val slotLabel: String = "",
    val bookingDate: String = "",
    val arrivalTime: String = "",
    val durationHours: Long = 1L,
    val pricePerHour: Long = 0L,
    val gstAmount: Long = 0L,
    val platformFee: Long = 0L,
    val totalAmount: Long = 0L,
    val paymentMethod: String = "UPI",
    val paymentStatus: String = "PAID",
    val paymentRef: String = "",
    val qrCodeData: String = "",
    val bookingStatus: String = "CONFIRMED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: BookingStatus get() = BookingStatus.fromRaw(bookingStatus)
    val vehicleTypeEnum: VehicleType get() = VehicleType.fromRaw(vehicleType)
    val paymentMethodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val lotId: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Complaint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val lotId: String? = null,
    val subject: String = "",
    val message: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ComplaintStatus get() = ComplaintStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val commissionPercent: Double = 8.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CityAnchor(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

val INDIA_CITIES = listOf(
    CityAnchor("All India", 20.5937, 78.9629),
    CityAnchor("Mumbai", 19.0760, 72.8777),
    CityAnchor("Delhi NCR", 28.6139, 77.2090),
    CityAnchor("Bengaluru", 12.9716, 77.5946),
    CityAnchor("Hyderabad", 17.3850, 78.4867),
    CityAnchor("Pune", 18.5204, 73.8567),
    CityAnchor("Chennai", 13.0827, 80.2707),
    CityAnchor("Kolkata", 22.5726, 88.3639),
    CityAnchor("Ahmedabad", 23.0225, 72.5714)
)
