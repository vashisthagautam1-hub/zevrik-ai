package com.example.core

import java.security.SecureRandom

data class ReferralState(
    val myInviteCode: String,
    val myInviteLink: String,
    val appliedFriendCode: String? = null,
    val scansCompletedSinceReferral: Int = 0,
    val friendRewardUnlocked: Boolean = false,
    val successfulInvitesCount: Int = 0,
    val totalPremiumDaysEarned: Int = 0,
    val premiumExpiresAtMillis: Long = 0L,
    val maxRewardsCap: Int = ReferralPolicy.MAX_REWARDED_INVITES
) {
    val isPremiumActive: Boolean
        get() = premiumExpiresAtMillis > System.currentTimeMillis()

    val canEarnMoreRewards: Boolean
        get() = successfulInvitesCount < maxRewardsCap
}

enum class ReferralApplyResult {
    APPLIED,
    INVALID_FORMAT,
    SELF_CODE_NOT_ALLOWED,
    ALREADY_APPLIED
}

object ReferralPolicy {
    const val SCANS_REQUIRED_FOR_REWARD = 3
    const val REWARD_DAYS_PER_REFERRAL = 7
    const val MAX_REWARDED_INVITES = 4 // Cap at 28 days total referral premium per user
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val CODE_REGEX = Regex("^ZEV-[A-Z2-9]{6}$")

    fun generateInviteCode(): String {
        val random = SecureRandom()
        val suffix = buildString {
            repeat(6) {
                append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
            }
        }
        return "ZEV-$suffix"
    }

    fun buildInviteLink(code: String): String = "https://zevrik.app/i/$code"

    fun isValidCodeFormat(raw: String): Boolean {
        return CODE_REGEX.matches(raw.trim().uppercase())
    }

    fun normalizeCode(raw: String): String = raw.trim().uppercase()

    fun applyFriendCode(
        current: ReferralState,
        rawFriendCode: String
    ): Pair<ReferralState, ReferralApplyResult> {
        if (!current.appliedFriendCode.isNullOrBlank()) {
            return current to ReferralApplyResult.ALREADY_APPLIED
        }
        val normalized = normalizeCode(rawFriendCode)
        if (!isValidCodeFormat(normalized)) {
            return current to ReferralApplyResult.INVALID_FORMAT
        }
        if (normalized == current.myInviteCode) {
            return current to ReferralApplyResult.SELF_CODE_NOT_ALLOWED
        }
        return current.copy(
            appliedFriendCode = normalized,
            scansCompletedSinceReferral = 0,
            friendRewardUnlocked = false
        ) to ReferralApplyResult.APPLIED
    }

    fun onScanCompleted(
        current: ReferralState,
        nowMillis: Long = System.currentTimeMillis()
    ): ReferralState {
        if (current.appliedFriendCode.isNullOrBlank() || current.friendRewardUnlocked) {
            return current
        }
        val nextScans = (current.scansCompletedSinceReferral + 1)
            .coerceAtMost(SCANS_REQUIRED_FOR_REWARD)
        if (nextScans < SCANS_REQUIRED_FOR_REWARD) {
            return current.copy(scansCompletedSinceReferral = nextScans)
        }

        // Friend completed 3 scans -> unlock 7 days premium (if under cap)
        val newDays = REWARD_DAYS_PER_REFERRAL
        val baseTime = maxOf(nowMillis, current.premiumExpiresAtMillis)
        val addedMillis = newDays * 24L * 60L * 60L * 1000L
        return current.copy(
            scansCompletedSinceReferral = nextScans,
            friendRewardUnlocked = true,
            totalPremiumDaysEarned = current.totalPremiumDaysEarned + newDays,
            premiumExpiresAtMillis = baseTime + addedMillis
        )
    }

    fun grantInviterReward(
        current: ReferralState,
        nowMillis: Long = System.currentTimeMillis()
    ): ReferralState {
        if (!current.canEarnMoreRewards) return current
        val baseTime = maxOf(nowMillis, current.premiumExpiresAtMillis)
        val addedMillis = REWARD_DAYS_PER_REFERRAL * 24L * 60L * 60L * 1000L
        return current.copy(
            successfulInvitesCount = current.successfulInvitesCount + 1,
            totalPremiumDaysEarned = current.totalPremiumDaysEarned + REWARD_DAYS_PER_REFERRAL,
            premiumExpiresAtMillis = baseTime + addedMillis
        )
    }
}
