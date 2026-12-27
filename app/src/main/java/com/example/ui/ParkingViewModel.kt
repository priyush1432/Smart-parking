package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiParkingAssistant
import com.example.data.AppLanguage
import com.example.data.ApprovalStatus
import com.example.data.AvailabilitySource
import com.example.data.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.Booking
import com.example.data.BookingStatus
import com.example.data.ChatTurn
import com.example.data.Complaint
import com.example.data.ComplaintStatus
import com.example.data.LotCategory
import com.example.data.ParkingLot
import com.example.data.ParkingRepository
import com.example.data.PaymentMethod
import com.example.data.PlatformSettings
import com.example.data.PreferencesManager
import com.example.data.Review
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.Vehicle
import com.example.data.VehicleType
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class SortOption(val label: String) {
    DISTANCE("Nearest"),
    PRICE("Cheapest"),
    SLOTS("Most Slots")
}

sealed interface AiChatStatus {
    data object Idle : AiChatStatus
    data object Thinking : AiChatStatus
    data class Streaming(val partialText: String) : AiChatStatus
    data class Error(val message: String) : AiChatStatus
}

class ParkingViewModel(
    private val repository: ParkingRepository,
    private val preferencesManager: PreferencesManager,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    private val currentUserId: String = firebaseUser.uid
    val isAdmin: Boolean =
        firebaseUser.isEmailVerified && firebaseUser.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

    private val aiAssistant = AiParkingAssistant()

    private fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(tag, fallbackError, root)
                emit(UiState.Error(root.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    // Preferences
    val themeMode: StateFlow<ThemeMode> = preferencesManager.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.LIGHT)

    val appLanguage: StateFlow<AppLanguage> = preferencesManager.appLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.EN)

    // Firestore streams
    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("ParkingVM", "Failed to load profile")

    val vehicles: StateFlow<UiState<List<Vehicle>>> =
        repository.observeVehicles(currentUserId).toUiState("ParkingVM", "Failed to load vehicles")

    val approvedLots: StateFlow<UiState<List<ParkingLot>>> =
        repository.observeApprovedLots().toUiState("ParkingVM", "Failed to load parking locations")

    val ownerLots: StateFlow<UiState<List<ParkingLot>>> =
        repository.observeOwnerLots(currentUserId).toUiState("ParkingVM", "Failed to load operator listings")

    val allAdminLots: StateFlow<UiState<List<ParkingLot>>> =
        if (isAdmin) repository.observeAllLotsForAdmin().toUiState("ParkingVM", "Failed to load admin listings")
        else MutableStateFlow<UiState<List<ParkingLot>>>(UiState.Success(emptyList())).asStateFlow()

    val myBookings: StateFlow<UiState<List<Booking>>> =
        repository.observeMyBookings(currentUserId).toUiState("ParkingVM", "Failed to load bookings")

    val ownerBookings: StateFlow<UiState<List<Booking>>> =
        repository.observeOwnerBookings(currentUserId).toUiState("ParkingVM", "Failed to load lot bookings")

    val allAdminBookings: StateFlow<UiState<List<Booking>>> =
        if (isAdmin) repository.observeAllBookingsForAdmin().toUiState("ParkingVM", "Failed to load admin bookings")
        else MutableStateFlow<UiState<List<Booking>>>(UiState.Success(emptyList())).asStateFlow()

    val myComplaints: StateFlow<UiState<List<Complaint>>> =
        repository.observeMyComplaints(currentUserId).toUiState("ParkingVM", "Failed to load support tickets")

    val allAdminComplaints: StateFlow<UiState<List<Complaint>>> =
        if (isAdmin) repository.observeAllComplaintsForAdmin().toUiState("ParkingVM", "Failed to load admin complaints")
        else MutableStateFlow<UiState<List<Complaint>>>(UiState.Success(emptyList())).asStateFlow()

    val platformSettings: StateFlow<UiState<PlatformSettings>> =
        repository.observeSettings().toUiState("ParkingVM", "Failed to load platform settings")

    // Active Reviews for selected lot
    private val _selectedLotReviews = MutableStateFlow<List<Review>>(emptyList())
    val selectedLotReviews: StateFlow<List<Review>> = _selectedLotReviews.asStateFlow()
    private var activeReviewLotId: String? = null

    // Filters & GPS state (default: Mumbai BKC until live GPS fix resolves)
    private val _userLat = MutableStateFlow(19.0653)
    val userLat: StateFlow<Double> = _userLat.asStateFlow()

    private val _userLng = MutableStateFlow(72.8687)
    val userLng: StateFlow<Double> = _userLng.asStateFlow()

    private val _gpsActive = MutableStateFlow(false)
    val gpsActive: StateFlow<Boolean> = _gpsActive.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCity = MutableStateFlow("All India")
    val selectedCity: StateFlow<String> = _selectedCity.asStateFlow()

    private val _selectedCategory = MutableStateFlow<LotCategory?>(null)
    val selectedCategory: StateFlow<LotCategory?> = _selectedCategory.asStateFlow()

    private val _evOnly = MutableStateFlow(false)
    val evOnly: StateFlow<Boolean> = _evOnly.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.DISTANCE)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // AI Chat state
    private val _chatHistory = MutableStateFlow(
        listOf(
            ChatTurn(
                id = "welcome",
                fromUser = false,
                text = "Namaste! I'm your **Parking Spa AI** powered by Gemini High Thinking. Ask me to find the cheapest parking near you, EV fast-charging spots, alternatives when a lot is full, or exact ₹ GST cost estimates.",
                usedHighThinking = true
            )
        )
    )
    val chatHistory: StateFlow<List<ChatTurn>> = _chatHistory.asStateFlow()

    private val _aiStatus = MutableStateFlow<AiChatStatus>(AiChatStatus.Idle)
    val aiStatus: StateFlow<AiChatStatus> = _aiStatus.asStateFlow()

    private val _deepThinkingEnabled = MutableStateFlow(true)
    val deepThinkingEnabled: StateFlow<Boolean> = _deepThinkingEnabled.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(firebaseUser)
            if (isAdmin) {
                repository.seedIndiaHubs(currentUserId)
            }
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesManager.setLanguage(language)
            repository.updateLanguagePref(currentUserId, language)
        }
    }

    fun updateUserLocation(lat: Double, lng: Double, fromGps: Boolean) {
        _userLat.value = lat
        _userLng.value = lng
        _gpsActive.value = fromGps
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSelectedCity(city: String) { _selectedCity.value = city }
    fun setSelectedCategory(cat: LotCategory?) { _selectedCategory.value = cat }
    fun toggleEvOnly() { _evOnly.value = !_evOnly.value }
    fun setSortOption(option: SortOption) { _sortOption.value = option }
    fun toggleDeepThinking(enabled: Boolean) { _deepThinkingEnabled.value = enabled }

    fun saveRecentSearch(query: String) {
        val current = (userProfile.value as? UiState.Success)?.data?.recentSearches.orEmpty()
        viewModelScope.launch {
            repository.addRecentSearch(currentUserId, current, query)
        }
    }

    fun toggleFavorite(lotId: String) {
        val current = (userProfile.value as? UiState.Success)?.data?.favoriteLotIds.orEmpty()
        viewModelScope.launch {
            val res = repository.toggleFavorite(currentUserId, current, lotId)
            res.onFailure { _toastMessage.value = it.localizedMessage ?: "Couldn't update favorite" }
        }
    }

    fun updateProfile(displayName: String, phone: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProfile(currentUserId, displayName, phone)
            _isBusy.value = false
            res.onSuccess { _toastMessage.value = "Profile saved" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update profile" }
        }
    }

    fun addVehicle(plate: String, type: VehicleType, label: String, makePrimary: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addVehicle(currentUserId, plate, type, label, makePrimary)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Vehicle added"
                onDone()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Could not add vehicle"
            }
        }
    }

    fun deleteVehicle(vehicleId: String) {
        viewModelScope.launch {
            val res = repository.deleteVehicle(currentUserId, vehicleId)
            res.onFailure { _toastMessage.value = it.localizedMessage ?: "Could not remove vehicle" }
        }
    }

    fun bookParking(
        lot: ParkingLot,
        vehicleId: String,
        vehiclePlate: String,
        vehicleType: VehicleType,
        date: String,
        arrivalTime: String,
        durationHours: Int,
        paymentMethod: PaymentMethod,
        onConfirmed: (Booking) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createBookingTransaction(
                userId = currentUserId,
                lot = lot,
                vehicleId = vehicleId,
                vehiclePlate = vehiclePlate,
                vehicleType = vehicleType,
                bookingDate = date,
                arrivalTime = arrivalTime,
                durationHours = durationHours,
                paymentMethod = paymentMethod
            )
            _isBusy.value = false
            res.onSuccess { booking ->
                _toastMessage.value = "Booking confirmed! Slot ${booking.slotLabel} reserved."
                onConfirmed(booking)
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Booking failed"
            }
        }
    }

    fun cancelBooking(booking: Booking) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.cancelBookingTransaction(booking)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Booking cancelled & ₹${booking.totalAmount} refund initiated."
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Could not cancel booking"
            }
        }
    }

    fun loadReviewsForLot(lotId: String) {
        if (activeReviewLotId == lotId) return
        activeReviewLotId = lotId
        viewModelScope.launch {
            repository.observeReviews(lotId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w("ParkingVM", "Review stream error", error)
                }
                .collect { _selectedLotReviews.value = it }
        }
    }

    fun submitReview(lotId: String, rating: Int, comment: String, onDone: () -> Unit) {
        val name = (userProfile.value as? UiState.Success)?.data?.displayName
            ?: firebaseUser.displayName ?: "Driver"
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addReview(currentUserId, name, lotId, rating, comment)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Review published"
                onDone()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to submit review"
            }
        }
    }

    fun submitComplaint(subject: String, message: String, lotId: String? = null, onDone: () -> Unit) {
        val name = (userProfile.value as? UiState.Success)?.data?.displayName
            ?: firebaseUser.displayName ?: "Driver"
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitComplaint(currentUserId, name, subject, message, lotId)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Support ticket submitted"
                onDone()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to submit ticket"
            }
        }
    }

    // Operator actions
    fun registerOperatorLot(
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
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createOperatorLot(
                ownerId = currentUserId,
                name = name,
                city = city,
                category = category,
                address = address,
                latitude = lat,
                longitude = lng,
                totalSlots = totalSlots,
                availableSlots = availableSlots,
                bikePrice = bikePrice,
                carPrice = carPrice,
                evCharging = evCharging,
                covered = covered,
                cctv = cctv,
                valet = valet,
                vehicleTypes = buildList {
                    add(VehicleType.BIKE)
                    add(VehicleType.SCOOTER)
                    add(VehicleType.CAR)
                    add(VehicleType.SUV)
                    if (evCharging) add(VehicleType.EV)
                },
                openHours = openHours
            )
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Submitted for admin approval!"
                onDone()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to register lot"
            }
        }
    }

    fun adjustLotSlots(lot: ParkingLot, delta: Long) {
        val next = (lot.availableSlots + delta).coerceIn(0L, lot.totalSlots)
        viewModelScope.launch {
            val res = repository.updateLotSlots(lot.id, next, AvailabilitySource.OPERATOR_REPORTED)
            res.onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update slots" }
        }
    }

    fun verifyQrAndAdvance(qrToken: String, ownerBookingsList: List<Booking>) {
        val clean = qrToken.trim()
        if (clean.isBlank()) {
            _toastMessage.value = "Enter or paste a QR pass token"
            return
        }
        val match = ownerBookingsList.firstOrNull {
            it.qrCodeData.equals(clean, ignoreCase = true)
        }
        if (match == null) {
            _toastMessage.value = "No booking found for token '$clean'"
            return
        }
        val next = when (match.statusEnum) {
            BookingStatus.CONFIRMED -> BookingStatus.CHECKED_IN
            BookingStatus.CHECKED_IN -> BookingStatus.COMPLETED
            else -> {
                _toastMessage.value = "Booking is already ${match.statusEnum.label}"
                return
            }
        }
        viewModelScope.launch {
            val res = repository.operatorAdvanceBooking(match.id, next)
            res.onSuccess {
                _toastMessage.value = "${match.vehiclePlate} (${match.slotLabel}) → ${next.label}"
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to update check-in status"
            }
        }
    }

    // Admin actions
    fun seedIndiaHubs() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedIndiaHubs(currentUserId)
            _isBusy.value = false
            res.onSuccess { count ->
                _toastMessage.value = if (count > 0) "Seeded $count India parking hubs" else "All India hubs already exist"
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Seeding failed"
            }
        }
    }

    fun adminSetLotApproval(lotId: String, approval: ApprovalStatus, source: AvailabilitySource) {
        viewModelScope.launch {
            val res = repository.adminUpdateLotStatus(lotId, approval, source)
            res.onSuccess { _toastMessage.value = "Updated status to ${approval.label}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun adminResolveComplaint(complaintId: String, status: ComplaintStatus) {
        viewModelScope.launch {
            val res = repository.updateComplaintStatus(complaintId, status)
            res.onSuccess { _toastMessage.value = "Ticket marked ${status.label}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun adminUpdateCommission(percent: Double) {
        viewModelScope.launch {
            val res = repository.updateCommissionPercent(percent)
            res.onSuccess { _toastMessage.value = "Platform commission set to ${String.format(java.util.Locale.US, "%.1f", percent)}%" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    // AI Parking Assistant (gemini-4-carbon HIGH thinking + automatic failover)
    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiStatus.value is AiChatStatus.Thinking || _aiStatus.value is AiChatStatus.Streaming) return

        val deep = _deepThinkingEnabled.value
        val previousHistory = _chatHistory.value
        val userTurn = ChatTurn(id = UUID.randomUUID().toString(), fromUser = true, text = clean)
        _chatHistory.value = previousHistory + userTurn
        _aiStatus.value = AiChatStatus.Thinking

        val lotsSnapshot = (approvedLots.value as? UiState.Success)?.data.orEmpty()
        val vehiclesSnapshot = (vehicles.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            try {
                val reply = aiAssistant.askParkingAssistant(
                    userQuery = clean,
                    lots = lotsSnapshot,
                    vehicles = vehiclesSnapshot,
                    userLat = _userLat.value,
                    userLng = _userLng.value,
                    language = appLanguage.value,
                    useDeepThinking = deep,
                    history = previousHistory,
                    onStreamUpdate = { partial ->
                        _aiStatus.value = AiChatStatus.Streaming(partial)
                    }
                )
                if (reply.isNotBlank()) {
                    _chatHistory.value = _chatHistory.value + ChatTurn(
                        id = UUID.randomUUID().toString(),
                        fromUser = false,
                        text = reply,
                        usedHighThinking = deep
                    )
                    _aiStatus.value = AiChatStatus.Idle
                } else {
                    _aiStatus.value = AiChatStatus.Error("AI returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("ParkingVM", "AI request timed out", e)
                _aiStatus.value = AiChatStatus.Error("Request timed out. Try toggling Quick mode or asking again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ParkingVM", "AI request failed", e)
                _aiStatus.value = AiChatStatus.Error(
                    e.localizedMessage ?: "AI Assistant unavailable right now. Please try again."
                )
            }
        }
    }

    fun clearAiError() {
        _aiStatus.value = AiChatStatus.Idle
    }
}
