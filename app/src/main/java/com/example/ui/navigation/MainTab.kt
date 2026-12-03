package com.example.ui.navigation

/**
 * The 12 primary ShambaHub modules (shown in the navigation drawer) plus two
 * secondary destinations reached from other screens (ENTERPRISES, ADMIN).
 */
enum class MainTab(val title: String, val isPrimary: Boolean = true) {
    OVERVIEW("Overview"),
    CROPS("Crop Management"),
    LIVESTOCK("Livestock"),
    OPERATIONS("Farm Operations"),
    FINANCE("Finance"),
    PEOPLE("People & Workforce"),
    MARKETPLACE("Marketplace"),
    PLANNING("Planning & Tasks"),
    INTELLIGENCE("Farm Intelligence"),
    REPORTS("Reports & Analytics"),
    NOTIFICATIONS("Notifications"),
    SETTINGS("Settings"),

    // Secondary destinations (not in the primary list)
    ENTERPRISES("Enterprises", isPrimary = false),
    ADMIN("Platform Admin", isPrimary = false);

    companion object {
        val primary: List<MainTab> = entries.filter { it.isPrimary }
    }
}
