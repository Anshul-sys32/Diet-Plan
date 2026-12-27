package com.anshul.dietplan.domain.usecase

import com.anshul.dietplan.data.local.FoodCategory
import com.anshul.dietplan.data.local.FoodItemEntity
import com.anshul.dietplan.data.local.MealSwapEntity
import kotlin.math.roundToInt

fun FoodItemEntity.portion(grams: Int) = MealItem(
    name, grams,
    (caloriesPer100g * grams / 100).roundToInt(),
    (proteinPer100g * grams / 100).roundToInt(),
    (carbsPer100g * grams / 100).roundToInt(),
    (fatsPer100g * grams / 100).roundToInt()
)

data class MealChoices(
    val original: String,
    val alternatives: List<MealItem>
)

data class TrackedDay(
    val plan: DailyDietPlan,
    val completed: Set<Int>,
    val choices: Map<Pair<Int, Int>, MealChoices>
) {
    val eatenCalories = completed.sumOf { plan.meals[it].totalCalories }
    val eatenProtein = completed.sumOf { plan.meals[it].totalProtein }
}

class MealTracking(private val foods: List<FoodItemEntity>) {
    private val byName = foods.associateBy { it.name }

    // Always start from the generated item. Repeated swaps cannot accumulate rounding drift.
    private fun portions(original: MealItem, mode: ResolvedDayDiet): List<MealItem> {
        val source = byName[original.foodName] ?: return listOf(original)
        if (source.category == FoodCategory.SUPPLEMENT || original.protein <= 0) return listOf(original)
        val options = foods.filter {
            it.category == source.category && it.name != source.name && it.proteinPer100g > 0 &&
                (mode != ResolvedDayDiet.FALAHARI_VRAT || when (it.category) {
                    FoodCategory.CARB_REGULAR -> it.name == "Ripe Banana" || it.name == "Roasted Makhana"
                    FoodCategory.HEALTHY_FAT -> false
                    else -> true
                })
        }.mapNotNull { food ->
            val grams = (original.protein * 100.0 / food.proteinPer100g).roundToInt()
            if (grams !in 1..500) null else food.portion(grams).takeIf { it.protein == original.protein }
        }
        return listOf(original) + options
    }

    fun resolve(
        base: DailyDietPlan,
        logs: Map<Int, PlannedMeal>,
        swaps: List<MealSwapEntity>
    ): TrackedDay {
        val custom = base.resolvedDiet == ResolvedDayDiet.CUSTOM
        val saved = swaps.filter { !custom && it.date == base.panchang.date.toString() }
            .associate { (it.slot to it.original) to it.replacement }
        val choices = mutableMapOf<Pair<Int, Int>, MealChoices>()
        val completed = mutableSetOf<Int>()
        val used = mutableSetOf<Int>()
        val meals = base.meals.mapIndexed { slot, meal ->
            val key = meal.logKey ?: slot
            logs[key]?.let {
                completed.add(slot)
                used.add(key)
                return@mapIndexed it.copy(logKey = meal.logKey)
            }
            // People choose their own foods in a custom plan, so there is nothing to swap.
            if (custom) return@mapIndexed meal
            val options = meal.items.map { portions(it, base.resolvedDiet) }
            val items = meal.items.mapIndexed { index, original ->
                val name = saved[slot to original.foodName]
                options[index].firstOrNull { it.foodName == name } ?: original
            }
            meal.items.forEachIndexed { index, original ->
                val alternatives = options[index].filter { candidate ->
                    items.none { it.foodName == candidate.foodName }
                }
                if (alternatives.isNotEmpty()) {
                    choices[slot to index] = MealChoices(original.foodName, alternatives)
                }
            }
            meal.copy(items = items)
        }.toMutableList()
        // Food already eaten still counts after its meal is deleted or the diet type changes.
        logs.filterKeys { it !in used }.toSortedMap().forEach { (key, meal) ->
            completed.add(meals.size)
            meals.add(meal.copy(logKey = key))
        }
        return TrackedDay(base.copy(meals = meals), completed, choices)
    }
}
