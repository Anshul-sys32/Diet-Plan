package com.anshul.dietplan

import com.anshul.dietplan.data.local.SeedFoods
import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.domain.usecase.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CustomPlanTest {
    private val foods = SeedFoods.INITIAL_FOODS
    private val oats = DraftMeal(1001, "Breakfast", "8 AM", listOf(DraftItem("Rolled Oats", "50")))
    private val rice = DraftMeal(1002, "Lunch", "", listOf(DraftItem("Cooked Basmati / Steamed Rice", "200")))

    private fun day(drafts: List<DraftMeal>) = DailyDietPlan(
        AstronomicalTithiCalculator.getPanchangForDate(LocalDate.of(2026, 12, 27), 5.5), null,
        ResolvedDayDiet.CUSTOM, "", MacroTarget(2000, 100, 250, 60), CustomPlan.meals(drafts, foods)
    )

    @Test fun savedPlanRoundTripsAndReadsTheOldFormat() {
        assertEquals(listOf(oats, rice), CustomPlan.decode(CustomPlan.encode(listOf(oats, rice))))
        val old = CustomPlan.decode("""[{"title":"A","time":"","items":[{"food":"Dates","grams":30}]}]""")
        assertEquals(DraftMeal(100, "A", "", listOf(DraftItem("Dates", "30"))), old.single())
        assertTrue(CustomPlan.decode("broken").isEmpty())
    }

    @Test fun badWeightsBlockSavingAndAreNotCounted() {
        val bad = oats.copy(items = listOf(DraftItem("Rolled Oats", "")))
        assertFalse(CustomPlan.isComplete(listOf(bad), foods))
        assertTrue(CustomPlan.meals(listOf(bad), foods).isEmpty())
        assertTrue(CustomPlan.isComplete(listOf(oats), foods))
    }

    @Test fun eatenLogStaysWithItsMealAfterAnotherIsDeleted() {
        val tracker = MealTracking(foods)
        val eaten = CustomPlan.meals(listOf(rice), foods).single()
        val after = tracker.resolve(day(listOf(rice)), mapOf(1002 to eaten), emptyList())
        assertEquals(setOf(0), after.completed)
        assertEquals("Lunch", after.plan.meals.single().slotTitle)
        assertTrue(after.choices.isEmpty())
        // Deleting the eaten meal keeps what was eaten in the day's total.
        val deleted = tracker.resolve(day(listOf(oats)), mapOf(1002 to eaten), emptyList())
        assertEquals(2, deleted.plan.meals.size)
        assertEquals(eaten.totalCalories, deleted.eatenCalories)
    }
}
