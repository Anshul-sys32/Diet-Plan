package com.anshul.dietplan.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class FoodCategory {
    PROTEIN_NON_VEG,
    PROTEIN_EGG,
    PROTEIN_VEG,
    PROTEIN_VRAT,
    CARB_REGULAR,
    CARB_VRAT,
    HEALTHY_FAT,
    DAIRY_SIDE,
    SUPPLEMENT,
    SEEDS,
    DRY_FRUIT
}

@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: FoodCategory,
    val caloriesPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatsPer100g: Double,
    val unitLabel: String = "g"
)