package com.anshul.dietplan

import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.domain.usecase.UserPanchangRules
import com.anshul.dietplan.notifications.AlertPolicy
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

class AlertPolicyTest {
    @Test fun nextCheckFollowsLocalClockAcrossDst() {
        val before = ZonedDateTime.parse("2026-12-16T05:59:00+05:30[Asia/Kolkata]")
        assertEquals(before.plusMinutes(1), AlertPolicy.nextCheck(before))
        val spring = ZonedDateTime.parse("2026-03-07T06:00:00-05:00[America/New_York]")
        val autumn = ZonedDateTime.parse("2026-10-31T06:00:00-04:00[America/New_York]")
        assertEquals(23L, Duration.between(spring, AlertPolicy.nextCheck(spring)).toHours())
        assertEquals(25L, Duration.between(autumn, AlertPolicy.nextCheck(autumn)).toHours())
    }

    @Test fun onlyActiveRestrictionsProduceReminders() {
        val day = AstronomicalTithiCalculator.getPanchangForDate(LocalDate.parse("2026-11-08"), 5.5)
            .copy(isEkadashi = false, isPradosh = false, isPurnima = false, isAmavasya = false)
        val rules = UserPanchangRules(BaseDietType.PANCHANG_FLEX, restrictedWeekdays = emptySet())
        assertNull(AlertPolicy.message(day, rules))
        val festival = rules.copy(activeFestivalDates = setOf(day.date.toString()))
        assertTrue(AlertPolicy.message(day, festival)!!.contains("Diwali"))
        assertNull(AlertPolicy.message(day, festival.copy(baseDietType = BaseDietType.NON_VEG)))
        assertNull(AlertPolicy.message(day, festival.copy(baseDietType = BaseDietType.PURE_VEG)))
        val eggs = rules.copy(baseDietType = BaseDietType.EGGETARIAN, restrictedWeekdays = setOf(day.dayOfWeek))
        assertTrue(AlertPolicy.message(day, eggs)!!.contains("Sunday"))
        assertTrue(AlertPolicy.message(day.copy(isEkadashi = true), rules.copy(falahariOnEkadashi = true))!!
            .contains("Falahari"))
    }
}
