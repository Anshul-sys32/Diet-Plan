package com.anshul.dietplan.domain.usecase

import com.anshul.dietplan.data.panchang.PanchangDayInfo
import java.time.DayOfWeek

enum class BaseDietType { PURE_VEG, EGGETARIAN, NON_VEG, PANCHANG_FLEX, CUSTOM }
enum class ResolvedDayDiet { NON_VEG_ALLOWED, EGGS_ONLY, PURE_VEG, FALAHARI_VRAT, CUSTOM }

data class UserPanchangRules(
    val baseDietType: BaseDietType,
    val restrictedWeekdays: Set<DayOfWeek> = setOf(
        DayOfWeek.TUESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.SATURDAY
    ),
    val vegOnEkadashi: Boolean = true,
    val falahariOnEkadashi: Boolean = false,
    val vegOnPradosh: Boolean = true,
    val vegOnPurnima: Boolean = true,
    val vegOnAmavasya: Boolean = true,
    val activeFestivalDates: Set<String> = emptySet() // ISO dates for Navratri, Shravan, etc.
)

class EvaluatePanchangDayUseCase {
    operator fun invoke(panchang: PanchangDayInfo, rules: UserPanchangRules): Pair<ResolvedDayDiet, String> {
        if (rules.baseDietType == BaseDietType.PURE_VEG) {
            // A vegetarian profile can still observe the Ekadashi fast.
            if (panchang.isEkadashi && rules.falahariOnEkadashi) {
                return ResolvedDayDiet.FALAHARI_VRAT to "Ekadashi Vrat (${panchang.tithiName})"
            }
            return ResolvedDayDiet.PURE_VEG to "Pure Vegetarian Profile"
        }
        if (rules.baseDietType == BaseDietType.CUSTOM) {
            return ResolvedDayDiet.CUSTOM to "Your meals · Panchang rules do not change them"
        }
        if (rules.baseDietType == BaseDietType.NON_VEG) {
            return ResolvedDayDiet.NON_VEG_ALLOWED to "Unrestricted Non-Veg Profile (${panchang.tithiName})"
        }

        val reasons = mutableListOf<String>()

        if (panchang.date.toString() in rules.activeFestivalDates) {
            reasons.add("Hindu Festival / Parva")
        }
        if (panchang.dayOfWeek in rules.restrictedWeekdays) {
            reasons.add(panchang.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() })
        }
        if (panchang.isEkadashi && (rules.vegOnEkadashi || rules.falahariOnEkadashi)) {
            reasons.add(panchang.tithiName)
        }
        if (panchang.isPradosh && rules.vegOnPradosh) reasons.add(panchang.tithiName)
        if (panchang.isPurnima && rules.vegOnPurnima) reasons.add("Purnima")
        if (panchang.isAmavasya && rules.vegOnAmavasya) reasons.add("Amavasya")

        if (reasons.isNotEmpty()) {
            val mode = if (panchang.isEkadashi && rules.falahariOnEkadashi) {
                ResolvedDayDiet.FALAHARI_VRAT
            } else {
                ResolvedDayDiet.PURE_VEG
            }
            return mode to "Restricted (${reasons.joinToString(" + ")})"
        }

        return when (rules.baseDietType) {
            BaseDietType.EGGETARIAN -> ResolvedDayDiet.EGGS_ONLY to "Unrestricted Day"
            else -> ResolvedDayDiet.NON_VEG_ALLOWED to "Unrestricted (${panchang.tithiName})"
        }
    }
}