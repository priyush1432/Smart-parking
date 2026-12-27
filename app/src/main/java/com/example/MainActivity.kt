package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppStrings
import com.example.data.ParkingLot
import com.example.data.ParkingRepository
import com.example.data.PlatformSettings
import com.example.data.PreferencesManager
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.configureAppCheck
import com.example.data.signOutUser
import com.example.ui.ParkingViewModel
import com.example.ui.components.AuthScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.BookingFlowSheet
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MapExploreScreen
import com.example.ui.screens.OperatorDashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ParkingSpaTheme
import com.example.ui.theme.StatusAvailable
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class MainTab(
    val tag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("nav_home", Icons.Filled.Home, Icons.Outlined.Home),
    MAP("nav_map", Icons.Filled.Map, Icons.Outlined.Map),
    BOOKINGS("nav_bookings", Icons.Filled.ConfirmationNumber, Icons.Outlined.ConfirmationNumber),
    AI("nav_ai", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    PROFILE("nav_profile", Icons.Filled.Person, Icons.Outlined.Person)
}

enum class SubScreen {
    NONE,
    OPERATOR,
    ADMIN
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check init with launch intent before any UI or ViewModel
        configureAppCheck(this, intent)

        // STEP 2: Full edge-to-edge display
        enableEdgeToEdge()

        setContent {
            ParkingSpaRoot()
        }
    }
}

@Composable
private fun ParkingSpaRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        ParkingSpaTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            AuthenticatedApp(firebaseUser = user)
        }
    }
}

@Composable
private fun AuthenticatedApp(firebaseUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: ParkingViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                ParkingViewModel(
                    repository = ParkingRepository(db),
                    preferencesManager = PreferencesManager(app),
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val language by vm.appLanguage.collectAsStateWithLifecycle()
    val strings = remember(language) { AppStrings(language) }
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val profileState by vm.userProfile.collectAsStateWithLifecycle()
    val vehiclesState by vm.vehicles.collectAsStateWithLifecycle()
    val approvedLotsState by vm.approvedLots.collectAsStateWithLifecycle()
    val ownerLotsState by vm.ownerLots.collectAsStateWithLifecycle()
    val adminLotsState by vm.allAdminLots.collectAsStateWithLifecycle()
    val myBookingsState by vm.myBookings.collectAsStateWithLifecycle()
    val ownerBookingsState by vm.ownerBookings.collectAsStateWithLifecycle()
    val adminBookingsState by vm.allAdminBookings.collectAsStateWithLifecycle()
    val myComplaintsState by vm.myComplaints.collectAsStateWithLifecycle()
    val adminComplaintsState by vm.allAdminComplaints.collectAsStateWithLifecycle()
    val settingsState by vm.platformSettings.collectAsStateWithLifecycle()
    val reviews by vm.selectedLotReviews.collectAsStateWithLifecycle()

    val userLat by vm.userLat.collectAsStateWithLifecycle()
    val userLng by vm.userLng.collectAsStateWithLifecycle()
    val gpsActive by vm.gpsActive.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val selectedCity by vm.selectedCity.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val evOnly by vm.evOnly.collectAsStateWithLifecycle()
    val sortOption by vm.sortOption.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val chatHistory by vm.chatHistory.collectAsStateWithLifecycle()
    val aiStatus by vm.aiStatus.collectAsStateWithLifecycle()
    val deepThinkingEnabled by vm.deepThinkingEnabled.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var subScreen by remember { mutableStateOf(SubScreen.NONE) }
    var bookingLot by remember { mutableStateOf<ParkingLot?>(null) }
    var mapFocusLot by remember { mutableStateOf<ParkingLot?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.consumeToast()
    }

    val profile = (profileState as? UiState.Success)?.data
    val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()
    val approvedLots = (approvedLotsState as? UiState.Success)?.data.orEmpty()
    val ownerLots = (ownerLotsState as? UiState.Success)?.data.orEmpty()
    val adminLots = (adminLotsState as? UiState.Success)?.data.orEmpty()
    val ownerBookings = (ownerBookingsState as? UiState.Success)?.data.orEmpty()
    val adminBookings = (adminBookingsState as? UiState.Success)?.data.orEmpty()
    val myComplaints = (myComplaintsState as? UiState.Success)?.data.orEmpty()
    val adminComplaints = (adminComplaintsState as? UiState.Success)?.data.orEmpty()
    val settings = (settingsState as? UiState.Success)?.data ?: PlatformSettings(commissionPercent = 8.0)

    fun tabLabel(tab: MainTab): String = when (tab) {
        MainTab.HOME -> strings.navHome
        MainTab.MAP -> strings.navMap
        MainTab.BOOKINGS -> strings.navBookings
        MainTab.AI -> strings.navAi
        MainTab.PROFILE -> strings.navProfile
    }

    ParkingSpaTheme(darkTheme = darkTheme) {
        when (subScreen) {
            SubScreen.OPERATOR -> {
                OperatorDashboardScreen(
                    ownerLots = ownerLots,
                    ownerBookings = ownerBookings,
                    onBack = { subScreen = SubScreen.NONE },
                    onAdjustSlots = vm::adjustLotSlots,
                    onVerifyQr = vm::verifyQrAndAdvance,
                    onRegisterLot = vm::registerOperatorLot
                )
            }

            SubScreen.ADMIN -> {
                AdminDashboardScreen(
                    allLots = adminLots,
                    allBookings = adminBookings,
                    allComplaints = adminComplaints,
                    settings = settings,
                    onBack = { subScreen = SubScreen.NONE },
                    onSeedHubs = vm::seedIndiaHubs,
                    onUpdateLotStatus = vm::adminSetLotApproval,
                    onResolveComplaint = vm::adminResolveComplaint,
                    onUpdateCommission = vm::adminUpdateCommission
                )
            }

            SubScreen.NONE -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isExpanded = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!isExpanded) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { activeTab = tab },
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tabLabel(tab)
                                                )
                                            },
                                            label = { Text(tabLabel(tab), maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = StatusAvailable,
                                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                indicatorColor = StatusAvailable.copy(alpha = 0.14f)
                                            ),
                                            modifier = Modifier.testTag(tab.tag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isExpanded) {
                                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { activeTab = tab },
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tabLabel(tab)
                                                )
                                            },
                                            label = { Text(tabLabel(tab)) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                when (activeTab) {
                                    MainTab.HOME -> HomeScreen(
                                        lotsState = approvedLotsState,
                                        profile = profile,
                                        userLat = userLat,
                                        userLng = userLng,
                                        gpsActive = gpsActive,
                                        searchQuery = searchQuery,
                                        selectedCity = selectedCity,
                                        selectedCategory = selectedCategory,
                                        evOnly = evOnly,
                                        sortOption = sortOption,
                                        language = language,
                                        strings = strings,
                                        darkTheme = darkTheme,
                                        isAdmin = vm.isAdmin,
                                        onSearchChange = vm::setSearchQuery,
                                        onCommitSearch = vm::saveRecentSearch,
                                        onCitySelect = vm::setSelectedCity,
                                        onCategorySelect = vm::setSelectedCategory,
                                        onToggleEv = vm::toggleEvOnly,
                                        onSortSelect = vm::setSortOption,
                                        onGpsUpdate = vm::updateUserLocation,
                                        onShowMessage = vm::showToast,
                                        onLotClick = { lot ->
                                            mapFocusLot = lot
                                            activeTab = MainTab.MAP
                                        },
                                        onBookLot = { bookingLot = it },
                                        onToggleFavorite = vm::toggleFavorite,
                                        onOpenMap = { activeTab = MainTab.MAP },
                                        onOpenSeedAdmin = vm::seedIndiaHubs
                                    )

                                    MainTab.MAP -> MapExploreScreen(
                                        lots = approvedLots,
                                        selectedCity = selectedCity,
                                        initialSelectedLot = mapFocusLot,
                                        reviews = reviews,
                                        userLat = userLat,
                                        userLng = userLng,
                                        strings = strings,
                                        darkTheme = darkTheme,
                                        onCitySelect = vm::setSelectedCity,
                                        onLoadReviews = vm::loadReviewsForLot,
                                        onSubmitReview = vm::submitReview,
                                        onBookLot = { bookingLot = it },
                                        onClearInitialLot = { mapFocusLot = null }
                                    )

                                    MainTab.BOOKINGS -> BookingsScreen(
                                        bookingsState = myBookingsState,
                                        language = language,
                                        strings = strings,
                                        onCancelBooking = vm::cancelBooking,
                                        onExploreClick = { activeTab = MainTab.HOME }
                                    )

                                    MainTab.AI -> AiAssistantScreen(
                                        history = chatHistory,
                                        aiStatus = aiStatus,
                                        deepThinkingEnabled = deepThinkingEnabled,
                                        activeLotsCount = approvedLots.size,
                                        language = language,
                                        strings = strings,
                                        onToggleDeepThinking = vm::toggleDeepThinking,
                                        onSendPrompt = vm::sendAiPrompt,
                                        onDismissError = vm::clearAiError
                                    )

                                    MainTab.PROFILE -> ProfileScreen(
                                        profile = profile,
                                        vehicles = vehicles,
                                        allLots = approvedLots,
                                        myComplaints = myComplaints,
                                        isAdmin = vm.isAdmin,
                                        themeMode = themeMode,
                                        language = language,
                                        strings = strings,
                                        onUpdateProfile = vm::updateProfile,
                                        onAddVehicle = vm::addVehicle,
                                        onDeleteVehicle = vm::deleteVehicle,
                                        onThemeChange = vm::setThemeMode,
                                        onLanguageChange = vm::setLanguage,
                                        onSubmitComplaint = { subj, msg, done ->
                                            vm.submitComplaint(subj, msg, null, done)
                                        },
                                        onOpenOperator = { subScreen = SubScreen.OPERATOR },
                                        onOpenAdmin = { subScreen = SubScreen.ADMIN },
                                        onSelectFavoriteLot = { lot ->
                                            mapFocusLot = lot
                                            activeTab = MainTab.MAP
                                        },
                                        onShowMessage = vm::showToast,
                                        onSignOut = { signOutUser(credentialManager, scope) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Booking Modal Bottom Sheet
        bookingLot?.let { lot ->
            BookingFlowSheet(
                lot = lot,
                vehicles = vehicles,
                isBusy = isBusy,
                strings = strings,
                onDismiss = { bookingLot = null },
                onConfirmBooking = { vehId, plate, type, date, time, hours, payMethod, onDone ->
                    vm.bookParking(lot, vehId, plate, type, date, time, hours, payMethod, onDone)
                }
            )
        }
    }
}
