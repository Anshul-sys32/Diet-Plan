package com.anshul.dietplan.domain.usecase

data class GroceryItem(val name: String, val grams: Int)

/** Total quantity of each planned food across several days, as served (cooked) weights. */
fun groceryList(plans: List<DailyDietPlan>): List<GroceryItem> =
    plans.flatMap { plan -> plan.meals.flatMap { it.items } }
        .groupBy { it.foodName }
        .map { (name, items) -> GroceryItem(name, items.sumOf { it.grams }) }
        .sortedBy { it.name }

fun formatGrams(grams: Int): String =
    if (grams < 1000) "$grams g" else "${grams / 1000}.${(grams % 1000) / 100} kg"
