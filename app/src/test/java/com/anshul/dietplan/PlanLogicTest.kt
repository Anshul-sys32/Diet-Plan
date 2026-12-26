package com.anshul.dietplan

import com.anshul.dietplan.data.local.PanchangCacheEntity
import com.anshul.dietplan.data.local.SeedFoods
import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.data.panchang.FestivalRegistry
import com.anshul.dietplan.data.panchang.toPanchangDayInfo
import com.anshul.dietplan.data.repository.Sex
import com.anshul.dietplan.data.repository.UserProfileState
import com.anshul.dietplan.domain.usecase.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class PlanLogicTest {
    private val p = AstronomicalTithiCalculator.getPanchangForDate(LocalDate.of(2026, 12, 15), 5.5)

    private fun plan(mode: ResolvedDayDiet, calories: Int, extras: Set<String> = emptySet(), supplements: Boolean = true) =
        GenerateDailyDietUseCase()(
            p, mode, "", MacroTarget(calories, 120, 300, 70), supplements, SeedFoods.INITIAL_FOODS, extras
        )

    @Test fun menuCaloriesFollowTheTarget() {
        for (mode in ResolvedDayDiet.entries) for (target in listOf(1600, 2000, 2700, 3200)) {
            for (supplements in listOf(true, false)) {
                val planned = plan(mode, target, setOf("Almonds", "Chia Seeds"), supplements).plannedCalories
                assertTrue("$mode $target $supplements gave $planned", abs(planned - target) <= target * 0.05)
            }
        }
    }

    @Test fun vegetarianCanKeepEkadashiVrat() {
        val rules = UserPanchangRules(BaseDietType.PURE_VEG, falahariOnEkadashi = true)
        val evaluate = EvaluatePanchangDayUseCase()
        assertEquals(ResolvedDayDiet.FALAHARI_VRAT, evaluate(p.copy(isEkadashi = true), rules).first)
        assertEquals(ResolvedDayDiet.PURE_VEG, evaluate(p.copy(isEkadashi = false), rules).first)
    }

    @Test fun calorieEstimateDependsOnSex() {
        val calculate = MacroCalculatorUseCase()
        val male = UserProfileState(weightKg = 70)
        assertTrue(calculate(male).calories > calculate(male.copy(sex = Sex.FEMALE)).calories)
    }

    @Test fun fortnightTithiNumbersAreNormalised() {
        fun cached(number: Int, paksha: String) = PanchangCacheEntity(
            "2026-12-15", "k", "x", 0.0, 0.0, number, "t", paksha, "n", "y", "k", "", 0L
        ).toPanchangDayInfo()
        assertTrue(cached(11, "krishna").isEkadashi)
        assertEquals(26, cached(26, "Krishna").tithiNumber)
        assertTrue(cached(15, "Krishna").isAmavasya)
        assertFalse(cached(15, "Krishna").isPurnima)
        assertTrue(cached(15, "Shukla").isPurnima)
    }

    @Test fun everyNavratriDayIsListed() {
        for (start in listOf("2027-04-07", "2027-09-30")) for (offset in 0L..8L) {
            assertNotNull(FestivalRegistry.getFestivalName(LocalDate.parse(start).plusDays(offset)))
        }
    }

    @Test fun groceryListAddsUpQuantities() {
        val day = plan(ResolvedDayDiet.PURE_VEG, 2700)
        val once = groceryList(listOf(day)).associate { it.name to it.grams }
        val twice = groceryList(listOf(day, day)).associate { it.name to it.grams }
        assertEquals(once.mapValues { it.value * 2 }, twice)
        assertEquals("1.2 kg", formatGrams(1250))
    }
}
