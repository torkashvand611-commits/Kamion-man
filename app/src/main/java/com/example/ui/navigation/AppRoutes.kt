package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Calendar : AppRoute

    @Serializable
    data object Assistant : AppRoute

    @Serializable
    data object Finance : AppRoute

    @Serializable
    data object Profile : AppRoute
}

enum class BottomNavTab(
    val route: AppRoute,
    val label: String,
    val testTag: String
) {
    HOME(AppRoute.Home, "خانه", "nav_home"),
    CALENDAR(AppRoute.Calendar, "تقویم", "nav_calendar"),
    ASSISTANT(AppRoute.Assistant, "دستیار", "nav_assistant"),
    FINANCE(AppRoute.Finance, "حساب‌وکتاب", "nav_finance"),
    PROFILE(AppRoute.Profile, "پروفایل", "nav_profile")
}
