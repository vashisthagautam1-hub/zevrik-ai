package com.example

import com.example.core.ReferralApplyResult
import com.example.core.ReferralPolicy
import com.example.core.ReferralState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferralPolicyTest {

    private fun baseState(code: String = "ZEV-7K4M9P"): ReferralState = ReferralState(
        myInviteCode = code,
        myInviteLink = ReferralPolicy.buildInviteLink(code)
    )

    @Test
    fun `generateInviteCode matches ZEV-XXXXXX format and builds invite link`() {
        repeat(10) {
            val code = ReferralPolicy.generateInviteCode()
            assertTrue("Expected valid code format, got $code", ReferralPolicy.isValidCodeFormat(code))
            assertEquals("https://zevrik.app/i/$code", ReferralPolicy.buildInviteLink(code))
        }
    }

    @Test
    fun `applyFriendCode validates format, blocks self code and duplicates`() {
        val state = baseState("ZEV-7K4M9P")

        val (_, invalidRes) = ReferralPolicy.applyFriendCode(state, "BAD123")
        assertEquals(ReferralApplyResult.INVALID_FORMAT, invalidRes)

        val (_, selfRes) = ReferralPolicy.applyFriendCode(state, "zev-7k4m9p")
        assertEquals(ReferralApplyResult.SELF_CODE_NOT_ALLOWED, selfRes)

        val (appliedState, okRes) = ReferralPolicy.applyFriendCode(state, "  zev-9a2b3c ")
        assertEquals(ReferralApplyResult.APPLIED, okRes)
        assertEquals("ZEV-9A2B3C", appliedState.appliedFriendCode)

        val (_, dupRes) = ReferralPolicy.applyFriendCode(appliedState, "ZEV-2C3D4E")
        assertEquals(ReferralApplyResult.ALREADY_APPLIED, dupRes)
    }

    @Test
    fun `onScanCompleted unlocks 7 days premium only on 3rd scan`() {
        val now = 1_700_000_000_000L
        val (applied, _) = ReferralPolicy.applyFriendCode(baseState(), "ZEV-9A2B3C")

        val afterScan1 = ReferralPolicy.onScanCompleted(applied, nowMillis = now)
        assertEquals(1, afterScan1.scansCompletedSinceReferral)
        assertFalse(afterScan1.friendRewardUnlocked)
        assertEquals(0, afterScan1.totalPremiumDaysEarned)

        val afterScan2 = ReferralPolicy.onScanCompleted(afterScan1, nowMillis = now)
        assertEquals(2, afterScan2.scansCompletedSinceReferral)
        assertFalse(afterScan2.friendRewardUnlocked)
        assertEquals(0, afterScan2.totalPremiumDaysEarned)

        val afterScan3 = ReferralPolicy.onScanCompleted(afterScan2, nowMillis = now)
        assertEquals(3, afterScan3.scansCompletedSinceReferral)
        assertTrue(afterScan3.friendRewardUnlocked)
        assertEquals(7, afterScan3.totalPremiumDaysEarned)
        assertEquals(now + 7L * 24L * 60L * 60L * 1000L, afterScan3.premiumExpiresAtMillis)
    }

    @Test
    fun `grantInviterReward respects per-user MAX_REWARDED_INVITES cap`() {
        var state = baseState()
        val now = 1_700_000_000_000L

        repeat(ReferralPolicy.MAX_REWARDED_INVITES + 3) {
            state = ReferralPolicy.grantInviterReward(state, nowMillis = now)
        }

        assertEquals(ReferralPolicy.MAX_REWARDED_INVITES, state.successfulInvitesCount)
        assertEquals(ReferralPolicy.MAX_REWARDED_INVITES * 7, state.totalPremiumDaysEarned)
        assertFalse(state.canEarnMoreRewards)
    }
}
