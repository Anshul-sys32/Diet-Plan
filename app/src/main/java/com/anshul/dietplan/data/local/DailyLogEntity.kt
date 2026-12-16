package com.anshul.dietplan.data.local

import androidx.room.Entity
import com.anshul.dietplan.domain.usecase.MealItem
import com.anshul.dietplan.domain.usecase.PlannedMeal
import org.json.JSONArray
import org.json.JSONObject

// Store the eaten portions independently of future changes to goals and diet rules.
@Entity(tableName = "daily_logs", primaryKeys = ["date", "slot"])
data class DailyLogEntity(val date: String, val slot: Int, val snapshot: String) {
    fun meal(): PlannedMeal {
        val json = JSONObject(snapshot)
        val items = json.getJSONArray("items")
        return PlannedMeal(json.getString("title"), json.getString("time"),
            List(items.length()) { index ->
                val row = items.getJSONObject(index)
                MealItem(
                    row.getString("name"), row.getInt("grams"), row.getInt("calories"),
                    row.getInt("protein"), row.getInt("carbs"), row.getInt("fats")
                )
            })
    }

    companion object {
        fun from(date: String, slot: Int, meal: PlannedMeal): DailyLogEntity {
            val items = JSONArray()
            for (item in meal.items) {
                items.put(JSONObject().put("name", item.foodName).put("grams", item.grams)
                    .put("calories", item.calories).put("protein", item.protein)
                    .put("carbs", item.carbs).put("fats", item.fats))
            }
            val json = JSONObject().put("title", meal.slotTitle).put("time", meal.timing)
                .put("items", items)
            return DailyLogEntity(date, slot, json.toString())
        }
    }
}

@Entity(tableName = "meal_swaps", primaryKeys = ["date", "slot", "original"])
data class MealSwapEntity(
    val date: String,
    val slot: Int,
    val original: String,
    val replacement: String
)
