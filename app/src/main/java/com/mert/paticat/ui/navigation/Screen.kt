package com.mert.paticat.ui.navigation

/** Top-level routes. The three tabs (Bugün / Kedi / Geçmiş) live inside [Main] as a pager. */
sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding")
    data object Main : Screen("main")
    data object Settings : Screen("settings")
    data object Walk : Screen("walk")
    data object Activities : Screen("activities")
    data object Fishing : Screen("activities/fishing")
    data object Trail : Screen("activities/trail")
    data object Firefly : Screen("activities/firefly")
    data object Purr : Screen("activities/purr")
}
