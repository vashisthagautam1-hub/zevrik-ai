package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.analytics.AnalyticsTracker
import com.example.core.LocalAppCopy
import com.example.core.configureAppCheck
import com.example.core.copyFor
import com.example.data.repository.ZevrikRepository
import com.example.debug.AccuracyHarnessScreen
import com.example.domain.model.AppLanguage
import com.example.ui.components.ZevrikBottomBar
import com.example.ui.home.HomeScreen
import com.example.ui.navigation.AccuracyHarnessRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.OnboardingRoute
import com.example.ui.navigation.PaywallRoute
import com.example.ui.navigation.ReferralRoute
import com.example.ui.navigation.ResultRoute
import com.example.ui.navigation.ScanRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.WeeklyRoute
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.paywall.PaywallScreen
import com.example.ui.referral.ReferralScreen
import com.example.ui.result.ResultScreen
import com.example.ui.scan.ScanScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.ZevrikTheme
import com.example.ui.weekly.WeeklyReportScreen
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface AppStartState {
    data object Loading : AppStartState
    data class Ready(val onboardingDone: Boolean) : AppStartState
}

@HiltViewModel
class AppRootViewModel @Inject constructor(
    repository: ZevrikRepository,
    val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    val startState: StateFlow<AppStartState> = repository.userProfileFlow
        .map { profile ->
            AppStartState.Ready(onboardingDone = profile?.onboardingCompleted == true)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppStartState.Loading)

    val language: StateFlow<AppLanguage> = repository.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.HINGLISH)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            ZevrikTheme {
                ZevrikRootApp()
            }
        }
    }
}

@Composable
private fun ZevrikRootApp(
    viewModel: AppRootViewModel = hiltViewModel()
) {
    val startState by viewModel.startState.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val copy = copyFor(language)

    CompositionLocalProvider(LocalAppCopy provides copy) {
        when (val state = startState) {
            is AppStartState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is AppStartState.Ready -> {
                val navController = rememberNavController()
                val startDestination: Any = if (state.onboardingDone) HomeRoute else OnboardingRoute
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = backStackEntry?.destination

                LaunchedEffect(currentDestination?.route) {
                    val screenName = currentDestination?.route
                        ?.substringAfterLast(".")
                        ?.substringBefore("/")
                        ?.substringBefore("?")
                        ?: return@LaunchedEffect
                    viewModel.analyticsTracker.trackScreenVisit(screenName)
                }

                val openPaywall: (String) -> Unit = { source ->
                    navController.navigate(PaywallRoute(triggerSource = source)) {
                        launchSingleTop = true
                    }
                }

                val bottomBar: @Composable () -> Unit = {
                    val isHome = currentDestination?.hasRoute<HomeRoute>() == true
                    val isScan = currentDestination?.hasRoute<ScanRoute>() == true
                    val isWeekly = currentDestination?.hasRoute<WeeklyRoute>() == true

                    fun navigateTab(route: Any) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    ZevrikBottomBar(
                        isHome = isHome,
                        isScan = isScan,
                        isWeekly = isWeekly,
                        homeLabel = copy.tabHome,
                        scanLabel = copy.tabScan,
                        weeklyLabel = copy.tabWeekly,
                        onSelectHome = { navigateTab(HomeRoute) },
                        onSelectScan = { navigateTab(ScanRoute) },
                        onSelectWeekly = { navigateTab(WeeklyRoute) }
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination
                ) {
                    composable<OnboardingRoute> {
                        OnboardingScreen(
                            onOnboardingComplete = { showPaywallAfterOnboarding ->
                                navController.navigate(HomeRoute) {
                                    popUpTo(OnboardingRoute) { inclusive = true }
                                }
                                navController.navigate(ScanRoute) {
                                    launchSingleTop = true
                                }
                                if (showPaywallAfterOnboarding) {
                                    openPaywall("variant_b_onboarding")
                                }
                            }
                        )
                    }

                    composable<HomeRoute> {
                        HomeScreen(
                            onNavigateToScan = { navController.navigate(ScanRoute) },
                            onNavigateToWeekly = { navController.navigate(WeeklyRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenReferral = { navController.navigate(ReferralRoute) },
                            bottomBar = bottomBar
                        )
                    }

                    composable<ScanRoute> {
                        ScanScreen(
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenPaywall = openPaywall,
                            onResultReady = { navController.navigate(ResultRoute) },
                            bottomBar = bottomBar
                        )
                    }

                    composable<WeeklyRoute> {
                        WeeklyReportScreen(
                            onOpenPaywall = openPaywall,
                            bottomBar = bottomBar
                        )
                    }

                    composable<ResultRoute> {
                        ResultScreen(
                            onBackToScan = {
                                navController.popBackStack(ScanRoute, inclusive = false)
                            },
                            onOpenPaywall = openPaywall
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onEditProfile = { navController.navigate(OnboardingRoute) },
                            onOpenReferral = { navController.navigate(ReferralRoute) },
                            onOpenPaywall = openPaywall,
                            onDataDeleted = {
                                navController.navigate(OnboardingRoute) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onOpenAccuracyHarness = if (BuildConfig.DEBUG) {
                                { navController.navigate(AccuracyHarnessRoute) }
                            } else {
                                null
                            }
                        )
                    }

                    composable<ReferralRoute> {
                        ReferralScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<PaywallRoute> {
                        PaywallScreen(
                            onDismiss = { navController.popBackStack() }
                        )
                    }

                    if (BuildConfig.DEBUG) {
                        composable<AccuracyHarnessRoute> {
                            AccuracyHarnessScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
