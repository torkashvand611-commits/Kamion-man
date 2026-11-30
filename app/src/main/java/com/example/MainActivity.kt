package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.TruckProfileEntity
import com.example.data.preferences.UserPreferences
import com.example.ui.components.FloatingBottomPillBar
import com.example.ui.navigation.AppRoute
import com.example.ui.navigation.BottomNavTab
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AssistantViewModel
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CalendarViewModel
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.FinanceViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeViewModel
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfileViewModel
import com.example.ui.theme.BackgroundMatteBlack
import com.example.ui.theme.LightBackground
import com.example.ui.theme.MyTruckTheme
import com.example.ui.theme.PrimaryOrange
import com.example.worker.ReminderWorker
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private sealed interface RootTruckState {
    data object Loading : RootTruckState
    data object NeedsOnboarding : RootTruckState
    data class Ready(val profile: TruckProfileEntity) : RootTruckState
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(LightBackground.toArgb(), BackgroundMatteBlack.toArgb()),
            navigationBarStyle = SystemBarStyle.light(LightBackground.toArgb(), BackgroundMatteBlack.toArgb())
        )

        ReminderWorker.schedulePeriodic(applicationContext)
        val container = AppContainer(applicationContext)

        setContent {
            val prefs by container.preferences.preferencesFlow.collectAsState(initial = UserPreferences())
            val isDarkMode = prefs.isDarkMode

            LaunchedEffect(isDarkMode) {
                val barStyle = if (isDarkMode) {
                    SystemBarStyle.dark(BackgroundMatteBlack.toArgb())
                } else {
                    SystemBarStyle.light(LightBackground.toArgb(), BackgroundMatteBlack.toArgb())
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyTruckTheme(darkTheme = isDarkMode) {
                    MyTruckAppRoot(
                        container = container,
                        activityContext = this,
                        isDarkMode = isDarkMode
                    )
                }
            }
        }
    }
}

@Composable
private fun MyTruckAppRoot(
    container: AppContainer,
    activityContext: ComponentActivity,
    isDarkMode: Boolean
) {
    val rootStateFlow = remember(container) {
        container.repository.observeTruckProfile().map { profile ->
            if (profile == null) RootTruckState.NeedsOnboarding else RootTruckState.Ready(profile)
        }
    }
    val rootState by rootStateFlow.collectAsState(initial = RootTruckState.Loading)
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (rootState) {
            RootTruckState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryOrange)
                }
            }

            RootTruckState.NeedsOnboarding -> {
                OnboardingScreen(
                    onCompleteSetup = { driverName, brand, model, year, odometerKm ->
                        scope.launch {
                            container.repository.createInitialTruckSetup(
                                driverName = driverName,
                                brand = brand,
                                model = model,
                                buildYear = year,
                                currentOdometerKm = odometerKm
                            )
                        }
                    }
                )
            }

            is RootTruckState.Ready -> {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                val currentTab = when {
                    currentDestination?.hasRoute<AppRoute.Calendar>() == true -> BottomNavTab.CALENDAR
                    currentDestination?.hasRoute<AppRoute.Assistant>() == true -> BottomNavTab.ASSISTANT
                    currentDestination?.hasRoute<AppRoute.Finance>() == true -> BottomNavTab.FINANCE
                    currentDestination?.hasRoute<AppRoute.Profile>() == true -> BottomNavTab.PROFILE
                    else -> BottomNavTab.HOME
                }

                fun navigateToTab(tab: BottomNavTab) {
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.Home,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<AppRoute.Home> {
                            val homeVm: HomeViewModel = viewModel(
                                factory = HomeViewModel.factory(container.repository)
                            )
                            HomeScreen(
                                viewModel = homeVm,
                                isDarkMode = isDarkMode,
                                onToggleDarkMode = {
                                    scope.launch { container.preferences.setDarkMode(!isDarkMode) }
                                },
                                onNavigateToCalendar = { navigateToTab(BottomNavTab.CALENDAR) }
                            )
                        }
                        composable<AppRoute.Calendar> {
                            val calVm: CalendarViewModel = viewModel(
                                factory = CalendarViewModel.factory(container.repository)
                            )
                            CalendarScreen(viewModel = calVm)
                        }
                        composable<AppRoute.Assistant> {
                            val aiVm: AssistantViewModel = viewModel(
                                factory = AssistantViewModel.factory(
                                    activityContext.applicationContext,
                                    container.repository,
                                    container.aiRepository,
                                    container.preferences
                                )
                            )
                            AssistantScreen(
                                viewModel = aiVm,
                                onQuickOpenFinance = { navigateToTab(BottomNavTab.FINANCE) }
                            )
                        }
                        composable<AppRoute.Finance> {
                            val finVm: FinanceViewModel = viewModel(
                                factory = FinanceViewModel.factory(container.repository)
                            )
                            FinanceScreen(viewModel = finVm)
                        }
                        composable<AppRoute.Profile> {
                            val profVm: ProfileViewModel = viewModel(
                                factory = ProfileViewModel.factory(
                                    activityContext.applicationContext,
                                    container.repository,
                                    container.preferences,
                                    container.backupManager
                                )
                            )
                            ProfileScreen(viewModel = profVm)
                        }
                    }

                    FloatingBottomPillBar(
                        currentTab = currentTab,
                        onSelectTab = ::navigateToTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}
