package com.anshul.dietplan.domain.usecase

import com.anshul.dietplan.data.local.FoodItemEntity
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** Grams stay as typed text so a half-edited field is never silently replaced. */
data class DraftItem(val food: String, val grams: String = "100") {
    val validGrams: Int? get() = grams.toIntOrNull()?.takeIf { it in 1..3000 }
}

/** [id] stays with the meal when others are deleted, so eaten logs keep pointing at it. */
data class DraftMeal(
    val id: Int = Random.nextInt(1_000, Int.MAX_VALUE),
    val title: String,
    val time: String = "",
    val items: List<DraftItem>
)

object CustomPlan {
    fun decode(json: String): List<DraftMeal> = runCatching {
        val meals = JSONArray(json)
        List(meals.length()) { index ->
            val meal = meals.getJSONObject(index)
            val rows = meal.getJSONArray("items")
            DraftMeal(
                // Plans saved before ids existed get a range the generated menu never uses.
                id = meal.optInt("id", 100 + index),
                title = meal.optString("title", "Meal ${index + 1}"),
                time = meal.optString("time", ""),
                items = List(rows.length()) {
                    val row = rows.getJSONObject(it)
                    DraftItem(row.optString("food"), row.optString("grams", "100"))
                }
            )
        }
    }.getOrDefault(emptyList())

    fun encode(meals: List<DraftMeal>): String {
        val array = JSONArray()
        meals.forEach { meal ->
            val rows = JSONArray()
            meal.items.forEach { rows.put(JSONObject().put("food", it.food).put("grams", it.grams)) }
            array.put(
                JSONObject().put("id", meal.id).put("title", meal.title)
                    .put("time", meal.time).put("items", rows)
            )
        }
        return array.toString()
    }

    fun isComplete(meals: List<DraftMeal>, foods: List<FoodItemEntity>): Boolean {
        val names = foods.map { it.name }.toSet()
        val items = meals.flatMap { it.items }
        return items.isNotEmpty() && items.all { it.food in names && it.validGrams != null }
    }

    /** Meals with no usable food are left out. */
    fun meals(drafts: List<DraftMeal>, foods: List<FoodItemEntity>): List<PlannedMeal> {
        val byName = foods.associateBy { it.name }
        return drafts.mapNotNull { draft ->
            val items = draft.items.mapNotNull { row ->
                val grams = row.validGrams ?: return@mapNotNull null
                byName[row.food]?.portion(grams)
            }
            if (items.isEmpty()) null
            else PlannedMeal(draft.title.ifBlank { "Meal" }, draft.time, items, draft.id)
        }
    }
}
