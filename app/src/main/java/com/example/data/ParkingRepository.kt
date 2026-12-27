package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class ParkingRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val usersRef get() = db.collection("users")
    private val lotsRef get() = db.collection("parking_lots")
    private val bookingsRef get() = db.collection("bookings")
    private val reviewsRef get() = db.collection("reviews")
    private val complaintsRef get() = db.collection("complaints")
    private val settingsRef get() = db.collection("settings")

    private fun <T> safeSnapshotFlow(
        op: OperationType,
        path: String,
        upstream: Flow<T>
    ): Flow<T> = upstream.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        handleFirestoreError(fsError ?: error, op, path)
        throw error
    }

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId"
        emitAll(
            safeSnapshotFlow(
                OperationType.GET,
                path,
                usersRef.document(userId).snapshots().map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            )
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = usersRef.document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val displayName = user.displayName?.takeIf { it.isNotBlank() }?.take(100)
                    ?: user.email?.substringBefore("@")?.take(100)
                    ?: "Parking Spa Driver"
                val payload = mutableMapOf<String, Any>(
                    "userId" to user.uid,
                    "displayName" to displayName,
                    "preferredLanguage" to "EN",
                    "favoriteLotIds" to emptyList<String>(),
                    "recentSearches" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.email?.takeIf { it.isNotBlank() }?.let { payload["email"] = it.take(200) }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(userId: String, displayName: String, phone: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            require(displayName.trim().length in 1..100) { "Name must be 1–100 characters" }
            val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanPhone != null) {
                require(cleanPhone.length <= 24) { "Phone number too long" }
            }
            val map = mutableMapOf<String, Any>(
                "displayName" to displayName.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhone != null) map["phone"] = cleanPhone
            usersRef.document(userId).update(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLanguagePref(userId: String, language: AppLanguage): Result<Unit> {
        val path = "users/$userId"
        return try {
            usersRef.document(userId).update(
                mapOf("preferredLanguage" to language.code, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(userId: String, currentFavs: List<String>, lotId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val updated = if (lotId in currentFavs) currentFavs - lotId else (currentFavs + lotId).takeLast(50)
            usersRef.document(userId).update(
                mapOf("favoriteLotIds" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addRecentSearch(userId: String, current: List<String>, query: String): Result<Unit> {
        val clean = query.trim().take(60)
        if (clean.length < 2) return Result.success(Unit)
        val path = "users/$userId"
        return try {
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(10)
            usersRef.document(userId).update(
                mapOf("recentSearches" to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- VEHICLES ---

    fun observeVehicles(userId: String): Flow<List<Vehicle>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/vehicles"
        emitAll(
            safeSnapshotFlow(
                OperationType.LIST,
                path,
                usersRef.document(userId).collection("vehicles").snapshots().map { snap ->
                    snap.toObjects(Vehicle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.primary }
                }
            )
        )
    }

    suspend fun addVehicle(
        userId: String,
        plateNumber: String,
        vehicleType: VehicleType,
        label: String,
        makePrimary: Boolean
    ): Result<Unit> {
        val docRef = usersRef.document(userId).collection("vehicles").document()
        return try {
            val cleanPlate = plateNumber.trim().uppercase(Locale.ROOT)
            val cleanLabel = label.trim()
            require(cleanPlate.length in 3..24) { "Enter a valid plate number (e.g. MH 02 AB 1234)" }
            require(cleanLabel.length in 1..60) { "Enter a vehicle label" }
            val payload = mapOf(
                "userId" to userId,
                "plateNumber" to cleanPlate,
                "vehicleType" to vehicleType.name,
                "label" to cleanLabel,
                "primary" to makePrimary,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteVehicle(userId: String, vehicleId: String): Result<Unit> {
        val path = "users/$userId/vehicles/$vehicleId"
        return try {
            usersRef.document(userId).collection("vehicles").document(vehicleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PARKING LOTS ---

    fun observeApprovedLots(): Flow<List<ParkingLot>> =
        safeSnapshotFlow(
            OperationType.LIST,
            "parking_lots",
            lotsRef.whereEqualTo("approvalStatus", "APPROVED").snapshots().map { snap ->
                snap.toObjects(ParkingLot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )

    fun observeOwnerLots(ownerId: String): Flow<List<ParkingLot>> = flow {
        require(ownerId.isNotBlank())
        emitAll(
            safeSnapshotFlow(
                OperationType.LIST,
                "parking_lots",
                lotsRef.whereEqualTo("ownerId", ownerId).snapshots().map { snap ->
                    snap.toObjects(ParkingLot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            )
        )
    }

    fun observeAllLotsForAdmin(): Flow<List<ParkingLot>> =
        safeSnapshotFlow(
            OperationType.LIST,
            "parking_lots",
            lotsRef.snapshots().map { snap ->
                snap.toObjects(ParkingLot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )

    suspend fun createOperatorLot(
        ownerId: String,
        name: String,
        city: String,
        category: LotCategory,
        address: String,
        latitude: Double,
        longitude: Double,
        totalSlots: Long,
        availableSlots: Long,
        bikePrice: Long,
        carPrice: Long,
        evCharging: Boolean,
        covered: Boolean,
        cctv: Boolean,
        valet: Boolean,
        vehicleTypes: List<VehicleType>,
        openHours: String,
        imageKey: String = "hero"
    ): Result<Unit> {
        val docRef = lotsRef.document()
        return try {
            val cleanName = name.trim()
            val cleanCity = city.trim()
            val cleanAddr = address.trim()
            require(cleanName.length in 2..120) { "Name must be 2–120 characters" }
            require(cleanCity.length in 2..60) { "City must be 2–60 characters" }
            require(cleanAddr.length in 5..240) { "Address must be 5–240 characters" }
            require(totalSlots in 1..5000) { "Capacity must be 1–5000" }
            require(availableSlots in 0..totalSlots) { "Available slots cannot exceed capacity" }
            val types = vehicleTypes.map { it.name }.ifEmpty { listOf("BIKE", "CAR") }.take(5)
            val payload = mapOf(
                "ownerId" to ownerId,
                "name" to cleanName,
                "city" to cleanCity,
                "category" to category.name,
                "address" to cleanAddr,
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "totalSlots" to totalSlots,
                "availableSlots" to availableSlots,
                "bikePricePerHour" to bikePrice.coerceIn(0L, 2000L),
                "carPricePerHour" to carPrice.coerceIn(0L, 5000L),
                "evChargingAvailable" to evCharging,
                "covered" to covered,
                "cctv" to cctv,
                "valet" to valet,
                "vehicleTypes" to types,
                "openHours" to openHours.trim().ifEmpty { "24 Hours" }.take(60),
                "availabilitySource" to AvailabilitySource.OPERATOR_REPORTED.name,
                "approvalStatus" to ApprovalStatus.PENDING.name,
                "rating" to 4.5,
                "reviewCount" to 0L,
                "imageKey" to imageKey.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateLotSlots(lotId: String, newAvailableSlots: Long, source: AvailabilitySource? = null): Result<Unit> {
        val path = "parking_lots/$lotId"
        return try {
            val map = mutableMapOf<String, Any>(
                "availableSlots" to newAvailableSlots.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            source?.let { map["availabilitySource"] = it.name }
            lotsRef.document(lotId).update(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateLotStatus(
        lotId: String,
        approvalStatus: ApprovalStatus,
        source: AvailabilitySource
    ): Result<Unit> {
        val path = "parking_lots/$lotId"
        return try {
            lotsRef.document(lotId).update(
                mapOf(
                    "approvalStatus" to approvalStatus.name,
                    "availabilitySource" to source.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedIndiaHubs(adminUid: String): Result<Int> {
        return try {
            var created = 0
            ParkingSeedData.INDIA_HUBS.forEach { seed ->
                val ref = lotsRef.document(seed.id)
                val existing = ref.get().await()
                if (!existing.exists()) {
                    ref.set(
                        mapOf(
                            "ownerId" to adminUid,
                            "name" to seed.name,
                            "city" to seed.city,
                            "category" to seed.category.name,
                            "address" to seed.address,
                            "latitude" to seed.latitude,
                            "longitude" to seed.longitude,
                            "totalSlots" to seed.totalSlots,
                            "availableSlots" to seed.availableSlots,
                            "bikePricePerHour" to seed.bikePricePerHour,
                            "carPricePerHour" to seed.carPricePerHour,
                            "evChargingAvailable" to seed.evChargingAvailable,
                            "covered" to seed.covered,
                            "cctv" to seed.cctv,
                            "valet" to seed.valet,
                            "vehicleTypes" to seed.vehicleTypes,
                            "openHours" to seed.openHours,
                            "availabilitySource" to seed.availabilitySource.name,
                            "approvalStatus" to ApprovalStatus.APPROVED.name,
                            "rating" to seed.rating,
                            "reviewCount" to seed.reviewCount,
                            "imageKey" to seed.imageKey,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    created++
                }
            }
            val settingRef = settingsRef.document("platform")
            if (!settingRef.get().await().exists()) {
                settingRef.set(
                    mapOf(
                        "commissionPercent" to 8.0,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "parking_lots")
            Result.failure(e)
        }
    }

    // --- BOOKINGS ---

    fun observeMyBookings(userId: String): Flow<List<Booking>> = flow {
        require(userId.isNotBlank())
        emitAll(
            safeSnapshotFlow(
                OperationType.LIST,
                "bookings",
                bookingsRef.whereEqualTo("userId", userId).snapshots().map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
            )
        )
    }

    fun observeOwnerBookings(ownerId: String): Flow<List<Booking>> = flow {
        require(ownerId.isNotBlank())
        emitAll(
            safeSnapshotFlow(
                OperationType.LIST,
                "bookings",
                bookingsRef.whereEqualTo("lotOwnerId", ownerId).snapshots().map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
            )
        )
    }

    fun observeAllBookingsForAdmin(): Flow<List<Booking>> =
        safeSnapshotFlow(
            OperationType.LIST,
            "bookings",
            bookingsRef.snapshots().map { snap ->
                snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )

    suspend fun createBookingTransaction(
        userId: String,
        lot: ParkingLot,
        vehicleId: String,
        vehiclePlate: String,
        vehicleType: VehicleType,
        bookingDate: String,
        arrivalTime: String,
        durationHours: Int,
        paymentMethod: PaymentMethod
    ): Result<Booking> {
        val bookingDoc = bookingsRef.document()
        val lotDoc = lotsRef.document(lot.id)
        return try {
            require(durationHours in 1..72) { "Duration must be 1–72 hours" }
            val pricePerHour = lot.priceFor(vehicleType).toLong()
            val baseAmount = pricePerHour * durationHours
            val platformFee = 10L
            val gstAmount = kotlin.math.round((baseAmount + platformFee) * 0.18).toLong()
            val totalAmount = baseAmount + platformFee + gstAmount
            val shortToken = UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.ROOT)
            val qrCodeData = "PSPA-${lot.id.take(6).uppercase(Locale.ROOT)}-$shortToken"
            val paymentRef = "RZP_SANDBOX_$shortToken"
            val slotFloor = if (vehicleType.usesBikeRate) "B1" else if (vehicleType == VehicleType.EV) "EV" else "L2"

            val createdSlotLabel = db.runTransaction { tx ->
                val lotSnap = tx.get(lotDoc)
                if (!lotSnap.exists()) throw IllegalStateException("Parking lot no longer exists.")
                val status = lotSnap.getString("approvalStatus") ?: "PENDING"
                if (status != "APPROVED") throw IllegalStateException("This parking location is not approved for booking.")
                val currentAvail = lotSnap.getLong("availableSlots") ?: 0L
                if (currentAvail <= 0L) throw IllegalStateException("No slots left! Please pick a nearby alternative.")
                val nextAvail = currentAvail - 1L
                val slotLabel = "$slotFloor-${nextAvail.toString().padStart(2, '0')}"

                tx.update(
                    lotDoc,
                    mapOf(
                        "availableSlots" to nextAvail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    bookingDoc,
                    mapOf(
                        "userId" to userId,
                        "lotId" to lot.id,
                        "lotName" to lot.name,
                        "lotCity" to lot.city,
                        "lotAddress" to lot.address,
                        "lotOwnerId" to lot.ownerId,
                        "vehicleId" to vehicleId.ifBlank { "quick_vehicle" },
                        "vehiclePlate" to vehiclePlate.trim().uppercase(Locale.ROOT).take(24),
                        "vehicleType" to vehicleType.name,
                        "slotLabel" to slotLabel,
                        "bookingDate" to bookingDate,
                        "arrivalTime" to arrivalTime,
                        "durationHours" to durationHours.toLong(),
                        "pricePerHour" to pricePerHour,
                        "gstAmount" to gstAmount,
                        "platformFee" to platformFee,
                        "totalAmount" to totalAmount,
                        "paymentMethod" to paymentMethod.name,
                        "paymentStatus" to PaymentStatus.PAID.name,
                        "paymentRef" to paymentRef,
                        "qrCodeData" to qrCodeData,
                        "bookingStatus" to BookingStatus.CONFIRMED.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                slotLabel
            }.await()

            Result.success(
                Booking(
                    id = bookingDoc.id,
                    userId = userId,
                    lotId = lot.id,
                    lotName = lot.name,
                    lotCity = lot.city,
                    lotAddress = lot.address,
                    lotOwnerId = lot.ownerId,
                    vehicleId = vehicleId.ifBlank { "quick_vehicle" },
                    vehiclePlate = vehiclePlate.trim().uppercase(Locale.ROOT).take(24),
                    vehicleType = vehicleType.name,
                    slotLabel = createdSlotLabel,
                    bookingDate = bookingDate,
                    arrivalTime = arrivalTime,
                    durationHours = durationHours.toLong(),
                    pricePerHour = pricePerHour,
                    gstAmount = gstAmount,
                    platformFee = platformFee,
                    totalAmount = totalAmount,
                    paymentMethod = paymentMethod.name,
                    paymentStatus = PaymentStatus.PAID.name,
                    paymentRef = paymentRef,
                    qrCodeData = qrCodeData,
                    bookingStatus = BookingStatus.CONFIRMED.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, bookingDoc.path)
            Result.failure(e)
        }
    }

    suspend fun cancelBookingTransaction(booking: Booking): Result<Unit> {
        val bookingDoc = bookingsRef.document(booking.id)
        val lotDoc = lotsRef.document(booking.lotId)
        return try {
            db.runTransaction { tx ->
                val bSnap = tx.get(bookingDoc)
                val status = bSnap.getString("bookingStatus") ?: ""
                if (status != BookingStatus.CONFIRMED.name) {
                    throw IllegalStateException("Only confirmed bookings can be cancelled.")
                }
                val lSnap = tx.get(lotDoc)
                val avail = lSnap.getLong("availableSlots") ?: 0L
                val total = lSnap.getLong("totalSlots") ?: avail
                tx.update(
                    bookingDoc,
                    mapOf(
                        "bookingStatus" to BookingStatus.CANCELLED.name,
                        "paymentStatus" to PaymentStatus.REFUNDED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (lSnap.exists() && avail < total) {
                    tx.update(
                        lotDoc,
                        mapOf(
                            "availableSlots" to avail + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bookingDoc.path)
            Result.failure(e)
        }
    }

    suspend fun operatorAdvanceBooking(bookingId: String, nextStatus: BookingStatus): Result<Unit> {
        val path = "bookings/$bookingId"
        return try {
            bookingsRef.document(bookingId).update(
                mapOf(
                    "bookingStatus" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REVIEWS ---

    fun observeReviews(lotId: String): Flow<List<Review>> = flow {
        require(lotId.isNotBlank())
        emitAll(
            safeSnapshotFlow(
                OperationType.LIST,
                "reviews",
                reviewsRef.whereEqualTo("lotId", lotId).snapshots().map { snap ->
                    snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
            )
        )
    }

    suspend fun addReview(userId: String, userName: String, lotId: String, rating: Int, comment: String): Result<Unit> {
        val docRef = reviewsRef.document()
        return try {
            require(rating in 1..5) { "Rating must be 1–5 stars" }
            docRef.set(
                mapOf(
                    "userId" to userId,
                    "userName" to userName.ifBlank { "Driver" }.take(100),
                    "lotId" to lotId,
                    "rating" to rating.toLong(),
                    "comment" to comment.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- COMPLAINTS ---

    fun observeMyComplaints(userId: String): Flow<List<Complaint>> = flow {
        require(userId.isNotBlank())
        emitAll(
            safeSnapshotFlow(
                OperationType.LIST,
                "complaints",
                complaintsRef.whereEqualTo("userId", userId).snapshots().map { snap ->
                    snap.toObjects(Complaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
            )
        )
    }

    fun observeAllComplaintsForAdmin(): Flow<List<Complaint>> =
        safeSnapshotFlow(
            OperationType.LIST,
            "complaints",
            complaintsRef.snapshots().map { snap ->
                snap.toObjects(Complaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )

    suspend fun submitComplaint(
        userId: String,
        userName: String,
        subject: String,
        message: String,
        lotId: String? = null
    ): Result<Unit> {
        val docRef = complaintsRef.document()
        return try {
            require(subject.trim().length in 3..120) { "Subject must be 3–120 characters" }
            require(message.trim().length in 5..1000) { "Message must be 5–1000 characters" }
            val map = mutableMapOf<String, Any>(
                "userId" to userId,
                "userName" to userName.ifBlank { "Driver" }.take(100),
                "subject" to subject.trim(),
                "message" to message.trim(),
                "status" to ComplaintStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            lotId?.takeIf { it.isNotBlank() }?.let { map["lotId"] = it.take(128) }
            docRef.set(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateComplaintStatus(complaintId: String, status: ComplaintStatus): Result<Unit> {
        val path = "complaints/$complaintId"
        return try {
            complaintsRef.document(complaintId).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SETTINGS ---

    fun observeSettings(): Flow<PlatformSettings> =
        safeSnapshotFlow(
            OperationType.GET,
            "settings/platform",
            settingsRef.document("platform").snapshots().map { snap ->
                snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: PlatformSettings(commissionPercent = 8.0)
            }
        )

    suspend fun updateCommissionPercent(percent: Double): Result<Unit> {
        val path = "settings/platform"
        return try {
            val clean = percent.coerceIn(0.0, 40.0)
            settingsRef.document("platform").set(
                mapOf(
                    "commissionPercent" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
