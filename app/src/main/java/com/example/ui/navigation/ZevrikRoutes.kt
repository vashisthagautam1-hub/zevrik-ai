package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object OnboardingRoute

@Serializable
data object HomeRoute

@Serializable
data object ScanRoute

@Serializable
data object WeeklyRoute

@Serializable
data object ResultRoute

@Serializable
data object SettingsRoute

@Serializable
data object ReferralRoute

@Serializable
data class PaywallRoute(val triggerSource: String = "manual")

@Serializable
data object AccuracyHarnessRoute
