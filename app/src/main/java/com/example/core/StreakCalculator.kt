package com.example.core

import com.example.data.local.MealEntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields

data class StreakBadge(
    val days: Int,
    val titleEn: String,
    val titleHi: String,
    val specialRoastEn: String,
    val specialRoastHi: String
)

data class StreakSummary(
    val currentStreak: Int,
    val longestStreak: Int,
    val todayMealCount: Int,
    val requiredMealsPerDay: Int = 2,
    val freezesRemainingThisWeek: Int,
    val usedFreezeDates: Set<LocalDate>,
    val unlockedBadges: List<StreakBadge>,
    val nextBadge: StreakBadge?
)

object StreakCalculator {

    const val MEALS_REQUIRED_PER_DAY = 2
    const val WEEKLY_FREEZE_ALLOWANCE = 1

    val ALL_BADGES = listOf(
        StreakBadge(
            days = 3,
            titleEn = "3-Day Tadka",
            titleHi = "3-Din Tadka",
            specialRoastEn = "3 days straight! Even the samosa stall uncle misses you.",
            specialRoastHi = "3 din lagaatar! Samosa wale bhaiya bhi pooch rahe hain kahan gayab ho."
        ),
        StreakBadge(
            days = 7,
            titleEn = "7-Day Thali Boss",
            titleHi = "7-Din Thali Boss",
            specialRoastEn = "Full week tracked! Your dal-chawal discipline is scarily consistent.",
            specialRoastHi = "Poora hafta track kiya! Aajkal toh ghar wale bhi impress ho jaayein."
        ),
        StreakBadge(
            days = 14,
            titleEn = "14-Day Masala Pro",
            titleHi = "14-Din Masala Pro",
            specialRoastEn = "Two weeks strong — your camera now knows paneer better than you.",
            specialRoastHi = "Do hafte solid! Tumhara camera ab paneer aur tofu mein farq samajh gaya hai."
        ),
        StreakBadge(
            days = 30,
            titleEn = "30-Day Ghar Ka Chef",
            titleHi = "30-Din Ghar Ka Chef",
            specialRoastEn = "30 days! At this point Zevrik owes your thali a lifetime achievement award.",
            specialRoastHi = "30 din! Zevrik ko ab tumhari plate ko lifetime award dena padega."
        ),
        StreakBadge(
            days = 60,
            titleEn = "60-Day Tiffin Legend",
            titleHi = "60-Din Tiffin Legend",
            specialRoastEn = "60 days! Even hidden ghee can't hide from you anymore.",
            specialRoastHi = "60 din! Ab toh chhupa hua ghee bhi tumse darta hai."
        ),
        StreakBadge(
            days = 100,
            titleEn = "100-Day Thali Maharaja",
            titleHi = "100-Din Thali Maharaja",
            specialRoastEn = "100 days! Legendary streak — Zevrik bows down to your plate.",
            specialRoastHi = "100 din! Salute hai boss, Zevrik bhi tumhari plate ke aage jhuk gaya."
        )
    )

    fun computeStreak(
        meals: List<MealEntryEntity>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StreakSummary {
        val countsByDate = meals.groupingBy { entry ->
            Instant.ofEpochMilli(entry.timestamp).atZone(zoneId).toLocalDate()
        }.eachCount()

        val qualifyingDates = countsByDate
            .filterValues { it >= MEALS_REQUIRED_PER_DAY }
            .keys

        val todayMealCount = countsByDate[today] ?: 0
        val currentWeekUsedFreezes = mutableSetOf<LocalDate>()

        if (qualifyingDates.isEmpty()) {
            return StreakSummary(
                currentStreak = 0,
                longestStreak = 0,
                todayMealCount = todayMealCount,
                freezesRemainingThisWeek = WEEKLY_FREEZE_ALLOWANCE,
                usedFreezeDates = emptySet(),
                unlockedBadges = emptyList(),
                nextBadge = ALL_BADGES.first()
            )
        }

        val earliestDate = qualifyingDates.minOrNull()!!
        val weekFreezesUsed = mutableMapOf<Pair<Int, Int>, Int>()
        val usedFreezeDates = mutableSetOf<LocalDate>()

        var runningStreak = 0
        var longestStreak = 0
        var cursor = earliestDate

        // Walk chronologically from earliest qualifying day up to yesterday,
        // applying at most 1 streak freeze per ISO week when a single missed day occurs.
        val endWalk = if (qualifyingDates.contains(today)) today else today.minusDays(1)
        while (!cursor.isAfter(endWalk)) {
            if (qualifyingDates.contains(cursor)) {
                runningStreak += 1
                if (runningStreak > longestStreak) longestStreak = runningStreak
            } else if (runningStreak > 0) {
                val weekKey = weekKey(cursor)
                val usedInWeek = weekFreezesUsed[weekKey] ?: 0
                val nextDayQualifies = !cursor.plusDays(1).isAfter(today) &&
                    (qualifyingDates.contains(cursor.plusDays(1)) || cursor == today.minusDays(1))

                if (usedInWeek < WEEKLY_FREEZE_ALLOWANCE && nextDayQualifies) {
                    weekFreezesUsed[weekKey] = usedInWeek + 1
                    usedFreezeDates.add(cursor)
                    // Streak is preserved (frozen), does not increment on the missed day
                } else {
                    runningStreak = 0
                }
            }
            cursor = cursor.plusDays(1)
        }

        val currentStreak = if (qualifyingDates.contains(today)) {
            runningStreak
        } else {
            // If today isn't qualified yet, streak remains alive if yesterday was qualified or frozen
            runningStreak
        }

        val todayWeekKey = weekKey(today)
        val usedThisWeek = weekFreezesUsed[todayWeekKey] ?: 0
        val freezesRemaining = (WEEKLY_FREEZE_ALLOWANCE - usedThisWeek).coerceAtLeast(0)
        usedFreezeDates.filterTo(currentWeekUsedFreezes) { weekKey(it) == todayWeekKey }

        val unlocked = ALL_BADGES.filter { longestStreak >= it.days || currentStreak >= it.days }
        val next = ALL_BADGES.firstOrNull { currentStreak < it.days }

        return StreakSummary(
            currentStreak = currentStreak,
            longestStreak = maxOf(longestStreak, currentStreak),
            todayMealCount = todayMealCount,
            freezesRemainingThisWeek = freezesRemaining,
            usedFreezeDates = usedFreezeDates,
            unlockedBadges = unlocked,
            nextBadge = next
        )
    }

    private fun weekKey(date: LocalDate): Pair<Int, Int> {
        val wf = WeekFields.ISO
        return date.get(wf.weekBasedYear()) to date.get(wf.weekOfWeekBasedYear())
    }
}
