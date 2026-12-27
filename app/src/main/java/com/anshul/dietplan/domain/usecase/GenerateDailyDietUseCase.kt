package com.anshul.dietplan.domain.usecase

import com.anshul.dietplan.data.local.FoodCategory
import com.anshul.dietplan.data.local.FoodItemEntity
import com.anshul.dietplan.data.panchang.FestivalRegistry
import com.anshul.dietplan.data.panchang.PanchangDayInfo
import kotlin.math.roundToInt

data class MealItem(
    val foodName: String,
    val grams: Int,
    val calories: Int,
    val protein: Int,
    val carbs: Int,
    val fats: Int
)

data class PlannedMeal(
    val slotTitle: String,
    val timing: String,
    val items: List<MealItem>,
    /** Key for eaten logs; null means the meal's position, as used by the generated menu. */
    val logKey: Int? = null
) {
    val totalCalories: Int get() = items.sumOf { it.calories }
    val totalProtein: Int get() = items.sumOf { it.protein }
}

data class DailyDietPlan(
    val panchang: PanchangDayInfo,
    val festivalName: String?,
    val resolvedDiet: ResolvedDayDiet,
    val statusReason: String,
    val targetMacros: MacroTarget,
    val meals: List<PlannedMeal>
) {
    val plannedCalories: Int get() = meals.sumOf { it.totalCalories }
    val plannedProtein: Int get() = meals.sumOf { it.totalProtein }
    val plannedCarbs: Int get() = meals.sumOf { meal -> meal.items.sumOf { it.carbs } }
    val plannedFats: Int get() = meals.sumOf { meal -> meal.items.sumOf { it.fats } }
}

class GenerateDailyDietUseCase {

    operator fun invoke(
        panchang: PanchangDayInfo,
        resolvedDiet: ResolvedDayDiet,
        statusReason: String,
        target: MacroTarget,
        includeSupplements: Boolean,
        foods: List<FoodItemEntity>,
        selectedFoodAdditions: Set<String> = emptySet()
    ): DailyDietPlan {
        val foodMap = foods.associateBy { it.name }
        val additions = selectedFoodAdditions.sorted().mapNotNull { name ->
            val food = foodMap[name] ?: return@mapNotNull null
            val grams = when (food.category) {
                FoodCategory.SEEDS -> 8
                FoodCategory.DRY_FRUIT -> 15
                else -> return@mapNotNull null
            }
            food.portion(grams)
        }

        // Size the menu to the calorie target: measure it at base portions, then scale
        // everything except fixed items (supplements and chosen add-ons) to fill the rest.
        fun menu(scale: Double) = menu(panchang, resolvedDiet, includeSupplements, foodMap, scale)
        val base = menu(1.0).flatMap { it.items }
        val fixed = base.filter { isFixed(it, foodMap) }.sumOf { it.calories } + additions.sumOf { it.calories }
        val scalable = base.filterNot { isFixed(it, foodMap) }.sumOf { it.calories }
        val scale = if (scalable == 0) 1.0
            else ((target.calories - fixed).toDouble() / scalable).coerceIn(0.35, 2.0)
        val meals = menu(scale)

        val personalizedMeals = if (additions.isEmpty()) meals else {
            meals.mapIndexed { index, meal ->
                if (index == 3) meal.copy(items = meal.items + additions) else meal
            }
        }

        return DailyDietPlan(
            panchang = panchang,
            festivalName = FestivalRegistry.getFestivalName(panchang.date),
            resolvedDiet = resolvedDiet,
            statusReason = statusReason,
            targetMacros = target,
            meals = personalizedMeals
        )
    }

    private fun isFixed(item: MealItem, foods: Map<String, FoodItemEntity>) =
        foods[item.foodName]?.category == FoodCategory.SUPPLEMENT || item.foodName == "Creatine Monohydrate"

    private fun menu(
        panchang: PanchangDayInfo,
        resolvedDiet: ResolvedDayDiet,
        includeSupplements: Boolean,
        foodMap: Map<String, FoodItemEntity>,
        scale: Double
    ): List<PlannedMeal> {
        fun portion(name: String, baseGrams: Int): MealItem {
            val f = foodMap[name]
            val factor = if (f?.category == FoodCategory.SUPPLEMENT) 1.0 else scale
            val g = ((baseGrams * factor) / 5.0).roundToInt() * 5
            val finalG = g.coerceAtLeast(5)
            return if (f != null) {
                f.portion(finalG)
            } else {
                MealItem(name, finalG, 0, 0, 0, 0)
            }
        }

        // Rotate non-veg anchors across allowed days (Chicken / Fish / Mutton)
        val nonVegLunch = when (panchang.dayOfWeek.value) {
            3 -> "Rohu / Surmai Fish Curry"
            else -> "Chicken Breast (Cooked)"
        }
        val nonVegDinner = when (panchang.dayOfWeek.value) {
            7 -> "Lean Mutton Curry"
            5 -> "Egg Bhurji"
            else -> "Chicken Breast (Cooked)"
        }

        return when (resolvedDiet) {
            ResolvedDayDiet.FALAHARI_VRAT -> listOf(
                PlannedMeal(
                    "1. Morning / Pre-Workout", "7:30 AM",
                    listOf(
                        portion("Ripe Banana", 180),
                        portion("Soaked Almonds & Walnuts", 20)
                    )
                ),
                PlannedMeal(
                    "2. Post-Workout / Breakfast", "10:00 AM",
                    buildList {
                        if (includeSupplements) {
                            add(portion("Whey Protein Concentrate", 35))
                            add(MealItem("Creatine Monohydrate", 5, 0, 0, 0, 0))
                        }
                        add(portion("Toned / Full-Cream Milk", 300))
                        add(portion("Ripe Banana", 120))
                    }
                ),
                PlannedMeal(
                    "3. Vrat Lunch", "1:30 PM",
                    listOf(
                        portion("Kuttu / Singhara Roti", 120),
                        portion("Vrat Paneer (Sendha Namak)", 140),
                        portion("Fresh Curd (Dahi)", 150)
                    )
                ),
                PlannedMeal(
                    "4. Evening Falahar Snack", "5:30 PM",
                    listOf(
                        portion("Roasted Makhana", 35),
                        portion("Roasted Peanuts (Vrat)", 35)
                    )
                ),
                PlannedMeal(
                    "5. Vrat Dinner", "8:30 PM",
                    listOf(
                        portion("Sabudana Khichdi", 220),
                        portion("Vrat Paneer (Sendha Namak)", 100),
                        portion("Toned / Full-Cream Milk", 200)
                    )
                )
            )

            else -> {
                val isNonVeg = resolvedDiet == ResolvedDayDiet.NON_VEG_ALLOWED
                val isEggsAllowed = isNonVeg || resolvedDiet == ResolvedDayDiet.EGGS_ONLY

                listOf(
                    PlannedMeal(
                        "1. Pre-Workout Fuel", "7:30 AM",
                        listOf(
                            portion("Ripe Banana", 180),
                            portion("Natural Peanut Butter", 25),
                            portion("Soaked Almonds & Walnuts", 15)
                        )
                    ),
                    PlannedMeal(
                        "2. Breakfast / Post-Workout", "10:00 AM",
                        buildList {
                            if (includeSupplements) {
                                add(portion("Whey Protein Concentrate", if (isNonVeg) 33 else 45))
                                add(MealItem("Creatine Monohydrate", 5, 0, 0, 0, 0))
                            }
                            add(portion("Toned / Full-Cream Milk", 250))
                            add(portion("Rolled Oats", 45))
                            if (isEggsAllowed) {
                                add(portion("Boiled Whole Eggs", 150)) // ~3 eggs
                            } else {
                                add(portion("Natural Peanut Butter", 15))
                            }
                        }
                    ),
                    PlannedMeal(
                        "3. Lunch", "1:30 PM",
                        listOf(
                            portion("Cooked Basmati / Steamed Rice", 220),
                            portion("Thick Dal / Rajma / Chole (Cooked)", 150),
                            if (isNonVeg) portion(nonVegLunch, 150) else portion("Paneer (Cottage Cheese)", 125),
                            portion("Fresh Curd (Dahi)", 120)
                        )
                    ),
                    PlannedMeal(
                        "4. Evening Snack", "5:30 PM",
                        listOf(
                            portion("Roasted Chana", 45),
                            portion("Roasted Makhana", 25),
                            portion("Toned / Full-Cream Milk", 200)
                        )
                    ),
                    PlannedMeal(
                        "5. Dinner", "8:30 PM",
                        listOf(
                            portion("Whole Wheat Roti (Phulka)", 110), // ~3 rotis
                            portion("Thick Dal / Rajma / Chole (Cooked)", 120),
                            when {
                                isNonVeg -> portion(nonVegDinner, 150)
                                isEggsAllowed -> portion("Egg Bhurji", 180)
                                else -> portion("Soya Chunks (Dry Weight)", 50)
                            },
                            portion("Fresh Curd (Dahi)", 100)
                        )
                    )
                )
            }
        }
    }
}
