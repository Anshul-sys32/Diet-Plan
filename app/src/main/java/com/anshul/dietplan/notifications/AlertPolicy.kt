package com.anshul.dietplan.notifications

import com.anshul.dietplan.data.panchang.FestivalRegistry
import com.anshul.dietplan.data.panchang.PanchangDayInfo
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.domain.usecase.EvaluatePanchangDayUseCase
import com.anshul.dietplan.domain.usecase.ResolvedDayDiet
import com.anshul.dietplan.domain.usecase.UserPanchangRules
import java.time.ZonedDateTime

object AlertPolicy {
    fun nextCheck(now: ZonedDateTime): ZonedDateTime {
        val today = now.toLocalDate().atTime(6, 0).atZone(now.zone)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    fun message(day: PanchangDayInfo, rules: UserPanchangRules): String? {
        if (rules.baseDietType == BaseDietType.PURE_VEG || rules.baseDietType == BaseDietType.NON_VEG) return null
        val (mode, reason) = EvaluatePanchangDayUseCase()(day, rules)
        val label = when (mode) {
            ResolvedDayDiet.PURE_VEG -> "Pure Veg"
            ResolvedDayDiet.FALAHARI_VRAT -> "Falahari Vrat"
            else -> return null
        }
        val festival = FestivalRegistry.getFestivalName(day.date)
        val detail = if (festival == null) reason else reason.replace("Hindu Festival / Parva", festival)
        return "$label today · $detail"
    }
}
