package com.anshul.dietplan

import com.anshul.dietplan.data.local.DailyLogEntity
import com.anshul.dietplan.data.local.MealSwapEntity
import com.anshul.dietplan.data.local.SeedFoods
import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.domain.usecase.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class DietPlanTest {
    private val date = LocalDate.of(2026, 12, 15)
    private val p = AstronomicalTithiCalculator.getPanchangForDate(date, 5.5)
    private val foods = SeedFoods.INITIAL_FOODS
    private val tracker = MealTracking(foods)
    private val evaluate = EvaluatePanchangDayUseCase()
    private fun plan(mode: ResolvedDayDiet) = GenerateDailyDietUseCase()(
        p, mode, "", MacroTarget(2700, 120, 300, 70), true, foods
    )

    @Test fun allProfilesOnRestrictedAndUnrestrictedDates() {
        val tithi = p.copy(isEkadashi = true)
        val rules = UserPanchangRules(BaseDietType.PANCHANG_FLEX,
            activeFestivalDates = setOf(date.toString()), falahariOnEkadashi = true)
        assertEquals(ResolvedDayDiet.FALAHARI_VRAT, evaluate(tithi, rules).first)
        // Vegetarians can opt into the Ekadashi vrat menu.
        assertEquals(ResolvedDayDiet.FALAHARI_VRAT, evaluate(tithi, rules.copy(baseDietType = BaseDietType.PURE_VEG)).first)
        assertEquals(ResolvedDayDiet.NON_VEG_ALLOWED, evaluate(tithi, rules.copy(baseDietType = BaseDietType.NON_VEG)).first)
        assertEquals(ResolvedDayDiet.PURE_VEG, evaluate(tithi, rules.copy(baseDietType = BaseDietType.EGGETARIAN, falahariOnEkadashi = false)).first)
        val normal = p.copy(isEkadashi = false, isPradosh = false, isPurnima = false, isAmavasya = false)
        val allowed = rules.copy(restrictedWeekdays = emptySet(), activeFestivalDates = emptySet())
        assertEquals(ResolvedDayDiet.EGGS_ONLY, evaluate(normal, allowed.copy(baseDietType = BaseDietType.EGGETARIAN)).first)
        assertEquals(ResolvedDayDiet.NON_VEG_ALLOWED, evaluate(normal, allowed).first)
        assertEquals(ResolvedDayDiet.PURE_VEG, evaluate(normal, allowed.copy(restrictedWeekdays = setOf(date.dayOfWeek))).first)
        assertEquals(ResolvedDayDiet.PURE_VEG, evaluate(normal, allowed.copy(activeFestivalDates = setOf(date.toString()))).first)
    }

    @Test fun deviceZoneUsesOffsetForRequestedDate() {
        val old = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            for (i in 0L..364L) {
                val day = date.plusDays(i)
                val offset = day.atTime(6, 0).atZone(TimeZone.getDefault().toZoneId()).offset.totalSeconds / 3600.0
                val actual = AstronomicalTithiCalculator.getPanchangForDate(day)
                assertEquals(AstronomicalTithiCalculator.getPanchangForDate(day, offset), actual)
                assertTrue(actual.tithiNumber in 1..30)
            }
        } finally {
            TimeZone.setDefault(old)
        }
    }

    @Test fun swapsRecomputeNutrientsPreserveProteinAndStayOnOneDay() {
        val base = plan(ResolvedDayDiet.NON_VEG_ALLOWED)
        val chicken = base.meals[2].items[2]
        val fish = "Rohu / Surmai Fish Curry"
        val swap = MealSwapEntity(date.toString(), 2, chicken.foodName, fish)
        val changed = tracker.resolve(base, emptyMap(), listOf(swap)).plan
        assertEquals(fish, changed.meals[2].items[2].foodName)
        assertEquals(chicken.protein, changed.meals[2].items[2].protein)
        assertNotEquals(chicken.grams, changed.meals[2].items[2].grams)
        assertNotEquals(base.plannedCalories, changed.plannedCalories)
        assertEquals(base, tracker.resolve(base, emptyMap(), listOf(swap.copy(date = "2027-01-01"))).plan)
        val veg = plan(ResolvedDayDiet.PURE_VEG)
        val options = tracker.resolve(veg, emptyMap(), emptyList()).choices.getValue(2 to 2)
        assertTrue(options.alternatives.any { it.foodName == "Firm Tofu" })
        assertTrue(options.alternatives.any { it.foodName.startsWith("Soya") })
        assertFalse(options.alternatives.any { it.foodName == fish })
        assertEquals(veg, tracker.resolve(veg, emptyMap(), listOf(swap.copy(original = options.original))).plan)
    }

    @Test fun checkOffPersistsEatenPortionsAndCanBeUndone() {
        val original = plan(ResolvedDayDiet.NON_VEG_ALLOWED).meals[2]
        val log = DailyLogEntity.from(date.toString(), 2, original)
        val veg = plan(ResolvedDayDiet.PURE_VEG)
        val day = tracker.resolve(veg, mapOf(2 to log.meal()), emptyList())
        assertEquals(original, day.plan.meals[2])
        assertEquals(original.totalCalories, day.eatenCalories)
        assertEquals(original.totalProtein, day.eatenProtein)
        assertTrue(day.choices.keys.none { it.first == 2 })
        val undone = tracker.resolve(veg, emptyMap(), emptyList())
        assertEquals(0, undone.eatenCalories)
        assertEquals(veg, undone.plan)
    }

    @Test fun fastingOptionsExcludeRegularGrainsAndSupplements() {
        val day = tracker.resolve(plan(ResolvedDayDiet.FALAHARI_VRAT), emptyMap(), emptyList())
        assertFalse(day.choices.containsKey(1 to 0))
        assertFalse(day.choices.containsKey(1 to 1))
        assertTrue(day.choices.values.flatMap { it.alternatives }.none {
            it.foodName.contains("Rice") || it.foodName.contains("Wheat") || it.foodName.contains("Oats")
        })
    }
}
