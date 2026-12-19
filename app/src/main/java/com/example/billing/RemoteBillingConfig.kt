package com.example.billing

import kotlin.math.roundToInt

enum class PaywallVariant(val key: String) {
    A_AFTER_FIRST_SCAN("A"),
    B_AFTER_ONBOARDING("B"),
    C_SOFT_THIRD_SCAN("C")
}

enum class SubscriptionPlanId(val productId: String) {
    MONTHLY("zevrik_monthly_149"),
    ANNUAL("zevrik_annual_799"),
    STUDENT_ANNUAL("zevrik_student_annual_499")
}

data class RemoteBillingConfig(
    val paywallVariant: PaywallVariant = PaywallVariant.A_AFTER_FIRST_SCAN,
    val priceMonthlyInr: Int = 149,
    val priceAnnualInr: Int = 799,
    val priceStudentAnnualInr: Int = 499,
    val trialDays: Int = 3,
    val freeDailyScansLimit: Int = 3
) {
    val annualMonthlyEquivalentInr: Int
        get() = BillingConfigCalculator.annualMonthlyEquivalent(priceAnnualInr)

    val annualSavingsPercent: Int
        get() = BillingConfigCalculator.annualSavingsPercent(priceMonthlyInr, priceAnnualInr)

    fun priceFor(plan: SubscriptionPlanId): Int = when (plan) {
        SubscriptionPlanId.MONTHLY -> priceMonthlyInr
        SubscriptionPlanId.ANNUAL -> priceAnnualInr
        SubscriptionPlanId.STUDENT_ANNUAL -> priceStudentAnnualInr
    }
}

object BillingConfigCalculator {
    fun parseVariant(raw: String?): PaywallVariant {
        return when (raw?.trim()?.uppercase()) {
            "B", "VARIANT_B", "AFTER_ONBOARDING" -> PaywallVariant.B_AFTER_ONBOARDING
            "C", "VARIANT_C", "SOFT_THIRD_SCAN" -> PaywallVariant.C_SOFT_THIRD_SCAN
            else -> PaywallVariant.A_AFTER_FIRST_SCAN
        }
    }

    fun annualMonthlyEquivalent(annualPriceInr: Int): Int {
        if (annualPriceInr <= 0) return 0
        return (annualPriceInr / 12.0).roundToInt()
    }

    fun annualSavingsPercent(monthlyPriceInr: Int, annualPriceInr: Int): Int {
        val yearlyAtMonthlyRate = monthlyPriceInr * 12
        if (yearlyAtMonthlyRate <= 0 || annualPriceInr >= yearlyAtMonthlyRate) return 0
        return (((yearlyAtMonthlyRate - annualPriceInr).toDouble() / yearlyAtMonthlyRate) * 100.0)
            .roundToInt()
            .coerceIn(0, 99)
    }

    fun canScanForFree(scansUsedToday: Int, freeDailyLimit: Int): Boolean {
        return scansUsedToday < freeDailyLimit
    }

    fun shouldShowVariantCSoftPrompt(
        scansUsedToday: Int,
        freeDailyLimit: Int,
        isPremium: Boolean
    ): Boolean {
        if (isPremium) return false
        return scansUsedToday == (freeDailyLimit - 1).coerceAtLeast(1)
    }
}
