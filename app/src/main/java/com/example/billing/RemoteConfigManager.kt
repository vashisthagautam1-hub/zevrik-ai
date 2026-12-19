package com.example.billing

import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteConfigManager @Inject constructor() {

    private val _config = MutableStateFlow(RemoteBillingConfig())
    val config: StateFlow<RemoteBillingConfig> = _config.asStateFlow()

    fun fetchAndActivate() {
        runCatching {
            val remoteConfig = Firebase.remoteConfig
            val settings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = 3600L
            }
            remoteConfig.setConfigSettingsAsync(settings)
            remoteConfig.setDefaultsAsync(
                mapOf(
                    KEY_PAYWALL_VARIANT to "A",
                    KEY_PRICE_MONTHLY_INR to 149L,
                    KEY_PRICE_ANNUAL_INR to 799L,
                    KEY_PRICE_STUDENT_ANNUAL_INR to 499L,
                    KEY_TRIAL_DAYS to 3L,
                    KEY_FREE_DAILY_SCANS_LIMIT to 3L
                )
            )
            applyCurrentValues()
            remoteConfig.fetchAndActivate().addOnCompleteListener {
                applyCurrentValues()
            }
        }
    }

    private fun applyCurrentValues() {
        runCatching {
            val rc = Firebase.remoteConfig
            val variant = BillingConfigCalculator.parseVariant(rc.getString(KEY_PAYWALL_VARIANT))
            val monthly = rc.getLong(KEY_PRICE_MONTHLY_INR).toInt().takeIf { it > 0 } ?: 149
            val annual = rc.getLong(KEY_PRICE_ANNUAL_INR).toInt().takeIf { it > 0 } ?: 799
            val student = rc.getLong(KEY_PRICE_STUDENT_ANNUAL_INR).toInt().takeIf { it > 0 } ?: 499
            val trialDays = rc.getLong(KEY_TRIAL_DAYS).toInt().coerceIn(0, 30)
            val freeLimit = rc.getLong(KEY_FREE_DAILY_SCANS_LIMIT).toInt().coerceIn(1, 20)

            _config.value = RemoteBillingConfig(
                paywallVariant = variant,
                priceMonthlyInr = monthly,
                priceAnnualInr = annual,
                priceStudentAnnualInr = student,
                trialDays = trialDays,
                freeDailyScansLimit = freeLimit
            )
        }
    }

    companion object {
        const val KEY_PAYWALL_VARIANT = "paywall_variant"
        const val KEY_PRICE_MONTHLY_INR = "price_monthly_inr"
        const val KEY_PRICE_ANNUAL_INR = "price_annual_inr"
        const val KEY_PRICE_STUDENT_ANNUAL_INR = "price_student_annual_inr"
        const val KEY_TRIAL_DAYS = "trial_days"
        const val KEY_FREE_DAILY_SCANS_LIMIT = "free_daily_scans_limit"
    }
}
