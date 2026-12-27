package com.example.data

class AppStrings(private val lang: AppLanguage) {
    private val isHi get() = lang == AppLanguage.HI

    val appName get() = "Parking Spa"
    val tagline get() = if (isHi) "भारत के लिए स्मार्ट पार्किंग" else "Smart Parking for India"

    // Navigation tabs
    val navHome get() = if (isHi) "होम" else "Home"
    val navMap get() = if (isHi) "मैप" else "Map"
    val navBookings get() = if (isHi) "बुकिंग" else "Bookings"
    val navAi get() = if (isHi) "एआई" else "AI Help"
    val navProfile get() = if (isHi) "प्रोफ़ाइल" else "Profile"

    // Home
    val searchPlaceholder get() = if (isHi) "शहर, मॉल, एयरपोर्ट या स्टेशन खोजें..." else "Search city, mall, airport or station..."
    val nearbyParking get() = if (isHi) "नज़दीकी पार्किंग" else "Nearby Parking"
    val availableSlots get() = if (isHi) "खाली स्लॉट" else "slots free"
    val fullLabel get() = if (isHi) "भरा हुआ" else "FULL"
    val limitedLabel get() = if (isHi) "सीमित" else "LIMITED"
    val availableLabel get() = if (isHi) "उपलब्ध" else "OPEN"
    val unverifiedLabel get() = if (isHi) "असत्यापित" else "UNVERIFIED"
    val recentSearches get() = if (isHi) "हालिया खोज" else "Recent Searches"
    val detectLocation get() = if (isHi) "लोकेशन खोजें" else "Detect GPS"
    val bookNow get() = if (isHi) "अभी बुक करें" else "Book Now"
    val directions get() = if (isHi) "रास्ता देखें" else "Directions"
    val sortDistance get() = if (isHi) "नज़दीकी" else "Nearest"
    val sortPrice get() = if (isHi) "सबसे सस्ता" else "Cheapest"
    val sortSlots get() = if (isHi) "ज़्यादा स्लॉट" else "Most Slots"

    // Booking & Receipt
    val activeBookings get() = if (isHi) "सक्रिय" else "Active"
    val pastBookings get() = if (isHi) "इतिहास" else "History"
    val confirmAndPay get() = if (isHi) "भुगतान करें और बुक करें" else "Pay & Reserve Slot"
    val cancelBooking get() = if (isHi) "बुकिंग रद्द करें" else "Cancel Booking"
    val qrEntryPass get() = if (isHi) "QR एंट्री पास" else "QR Entry Pass"
    val digitalReceipt get() = if (isHi) "डिजिटल रसीद" else "Digital Receipt"

    // AI Assistant
    val aiTitle get() = if (isHi) "पार्किंग एआई असिस्टेंट" else "AI Parking Assistant"
    val aiSubtitle get() = if (isHi) "गहन सोच मोड · लाइव डेटा" else "Deep Thinking · Live Parking Data"
    val aiPlaceholder get() = if (isHi) "पार्किंग, कीमत या EV के बारे में पूछें..." else "Ask about cheapest, EV, or nearest parking..."

    // Profile & Dashboards
    val myVehicles get() = if (isHi) "मेरे वाहन" else "My Vehicles"
    val addVehicle get() = if (isHi) "वाहन जोड़ें" else "Add Vehicle"
    val favorites get() = if (isHi) "पसंदीदा पार्किंग" else "Favorite Locations"
    val operatorDashboard get() = if (isHi) "ऑपरेटर डैशबोर्ड" else "Operator Dashboard"
    val adminConsole get() = if (isHi) "एडमिन कंसोल" else "Admin Console"
    val supportTitle get() = if (isHi) "सहायता और शिकायत" else "Customer Support"
    val themeTitle get() = if (isHi) "थीम" else "Appearance"
    val languageTitle get() = if (isHi) "भाषा" else "Language"
    val signOut get() = if (isHi) "साइन आउट" else "Sign Out"
}
