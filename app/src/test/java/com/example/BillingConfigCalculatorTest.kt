package com.example

import com.example.billing.BillingConfigCalculator
import com.example.billing.PaywallVariant
import com.example.billing.RemoteBillingConfig
import com.example.billing.SubscriptionPlanId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingConfigCalculatorTest {

    @Test
    fun `default RemoteBillingConfig calculates 67 INR per month and savings`() {
        val config = RemoteBillingConfig()
        assertEquals(67, config.annualMonthlyEquivalentInr)
        assertEquals(55, config.annualSavingsPercent)
        assertEquals(149, config.priceFor(SubscriptionPlanId.MONTHLY))
        assertEquals(799, config.priceFor(SubscriptionPlanId.ANNUAL))
        assertEquals(499, config.priceFor(SubscriptionPlanId.STUDENT_ANNUAL))
    }

    @Test
    fun `parseVariant handles A, B, C and fallback cleanly`() {
        assertEquals(PaywallVariant.A_AFTER_FIRST_SCAN, BillingConfigCalculator.parseVariant("A"))
        assertEquals(PaywallVariant.B_AFTER_ONBOARDING, BillingConfigCalculator.parseVariant("b"))
        assertEquals(PaywallVariant.C_SOFT_THIRD_SCAN, BillingConfigCalculator.parseVariant("VARIANT_C"))
        assertEquals(PaywallVariant.A_AFTER_FIRST_SCAN, BillingConfigCalculator.parseVariant("unknown"))
    }

    @Test
    fun `free daily scan gate and variant C soft trigger work accurately`() {
        assertTrue(BillingConfigCalculator.canScanForFree(scansUsedToday = 0, freeDailyLimit = 3))
        assertTrue(BillingConfigCalculator.canScanForFree(scansUsedToday = 2, freeDailyLimit = 3))
        assertFalse(BillingConfigCalculator.canScanForFree(scansUsedToday = 3, freeDailyLimit = 3))

        // Variant C triggers soft banner on 3rd scan (after 2 scans used today)
        assertFalse(BillingConfigCalculator.shouldShowVariantCSoftPrompt(1, 3, isPremium = false))
        assertTrue(BillingConfigCalculator.shouldShowVariantCSoftPrompt(2, 3, isPremium = false))
        assertFalse(BillingConfigCalculator.shouldShowVariantCSoftPrompt(2, 3, isPremium = true))
    }
}
