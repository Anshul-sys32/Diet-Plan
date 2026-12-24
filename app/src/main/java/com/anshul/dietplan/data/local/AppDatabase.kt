package com.anshul.dietplan.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration

@Database(
    entities = [FoodItemEntity::class, DailyLogEntity::class, MealSwapEntity::class, PanchangCacheEntity::class, WaterIntakeEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dietDao(): DietDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE daily_logs (
                        date TEXT NOT NULL, slot INTEGER NOT NULL,
                        snapshot TEXT NOT NULL, PRIMARY KEY(date, slot)
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE meal_swaps (
                        date TEXT NOT NULL, slot INTEGER NOT NULL,
                        original TEXT NOT NULL, replacement TEXT NOT NULL,
                        PRIMARY KEY(date, slot, original)
                    )
                """.trimIndent())
                // Only collapse exact copies of bundled foods from the old double seed.
                for (food in SeedFoods.INITIAL_FOODS) {
                    db.execSQL("""
                        DELETE FROM food_items WHERE name = ? AND id NOT IN (
                            SELECT MIN(id) FROM food_items WHERE name = ?
                            GROUP BY category, caloriesPer100g, proteinPer100g,
                                     carbsPer100g, fatsPer100g, unitLabel
                        )
                    """.trimIndent(), arrayOf(food.name, food.name))
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE panchang_cache (
                        date TEXT NOT NULL,
                        locationKey TEXT NOT NULL,
                        locationName TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        tithiNumber INTEGER NOT NULL,
                        tithiName TEXT NOT NULL,
                        paksha TEXT NOT NULL,
                        nakshatraName TEXT NOT NULL,
                        yogaName TEXT NOT NULL,
                        karanaName TEXT NOT NULL,
                        sunrise TEXT NOT NULL,
                        fetchedAt INTEGER NOT NULL,
                        PRIMARY KEY(date, locationKey)
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE water_intake (
                        date TEXT NOT NULL,
                        milliliters INTEGER NOT NULL,
                        PRIMARY KEY(date)
                    )
                """.trimIndent())
            }
        }

        fun getInstance(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "panchang_diet.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
        }
    }
}

object SeedFoods {
    val INITIAL_FOODS = listOf(
        // Non-Veg Proteins (cooked/edible weights)
        FoodItemEntity(name = "Chicken Breast (Cooked)", category = FoodCategory.PROTEIN_NON_VEG, caloriesPer100g = 165.0, proteinPer100g = 31.0, carbsPer100g = 0.0, fatsPer100g = 3.6),
        FoodItemEntity(name = "Rohu / Surmai Fish Curry", category = FoodCategory.PROTEIN_NON_VEG, caloriesPer100g = 145.0, proteinPer100g = 22.0, carbsPer100g = 2.0, fatsPer100g = 5.2),
        FoodItemEntity(name = "Lean Mutton Curry", category = FoodCategory.PROTEIN_NON_VEG, caloriesPer100g = 215.0, proteinPer100g = 25.0, carbsPer100g = 2.5, fatsPer100g = 11.5),

        // Eggs
        FoodItemEntity(name = "Boiled Whole Eggs", category = FoodCategory.PROTEIN_EGG, caloriesPer100g = 155.0, proteinPer100g = 13.0, carbsPer100g = 1.1, fatsPer100g = 11.0),
        FoodItemEntity(name = "Egg Bhurji", category = FoodCategory.PROTEIN_EGG, caloriesPer100g = 175.0, proteinPer100g = 12.5, carbsPer100g = 2.5, fatsPer100g = 12.8),

        // Pure Veg Proteins
        FoodItemEntity(name = "Paneer (Cottage Cheese)", category = FoodCategory.PROTEIN_VEG, caloriesPer100g = 265.0, proteinPer100g = 18.3, carbsPer100g = 3.4, fatsPer100g = 20.8),
        FoodItemEntity(name = "Soya Chunks (Dry Weight)", category = FoodCategory.PROTEIN_VEG, caloriesPer100g = 345.0, proteinPer100g = 52.0, carbsPer100g = 33.0, fatsPer100g = 0.5),
        FoodItemEntity(name = "Firm Tofu", category = FoodCategory.PROTEIN_VEG, caloriesPer100g = 144.0, proteinPer100g = 15.8, carbsPer100g = 3.5, fatsPer100g = 8.7),
        FoodItemEntity(name = "Thick Dal / Rajma / Chole (Cooked)", category = FoodCategory.PROTEIN_VEG, caloriesPer100g = 125.0, proteinPer100g = 7.5, carbsPer100g = 20.0, fatsPer100g = 1.8),
        FoodItemEntity(name = "Roasted Chana", category = FoodCategory.PROTEIN_VEG, caloriesPer100g = 369.0, proteinPer100g = 19.0, carbsPer100g = 58.0, fatsPer100g = 5.0),

        // Falahari / Vrat Proteins
        FoodItemEntity(name = "Vrat Paneer (Sendha Namak)", category = FoodCategory.PROTEIN_VRAT, caloriesPer100g = 265.0, proteinPer100g = 18.3, carbsPer100g = 3.4, fatsPer100g = 20.8),
        FoodItemEntity(name = "Roasted Peanuts (Vrat)", category = FoodCategory.PROTEIN_VRAT, caloriesPer100g = 567.0, proteinPer100g = 25.8, carbsPer100g = 16.1, fatsPer100g = 49.2),

        // Regular Carbs
        FoodItemEntity(name = "Cooked Basmati / Steamed Rice", category = FoodCategory.CARB_REGULAR, caloriesPer100g = 130.0, proteinPer100g = 2.7, carbsPer100g = 28.0, fatsPer100g = 0.3),
        FoodItemEntity(name = "Whole Wheat Roti (Phulka)", category = FoodCategory.CARB_REGULAR, caloriesPer100g = 265.0, proteinPer100g = 9.0, carbsPer100g = 52.0, fatsPer100g = 2.5),
        FoodItemEntity(name = "Rolled Oats", category = FoodCategory.CARB_REGULAR, caloriesPer100g = 379.0, proteinPer100g = 13.2, carbsPer100g = 67.7, fatsPer100g = 6.5),
        FoodItemEntity(name = "Ripe Banana", category = FoodCategory.CARB_REGULAR, caloriesPer100g = 89.0, proteinPer100g = 1.1, carbsPer100g = 22.8, fatsPer100g = 0.3),
        FoodItemEntity(name = "Roasted Makhana", category = FoodCategory.CARB_REGULAR, caloriesPer100g = 347.0, proteinPer100g = 9.7, carbsPer100g = 76.9, fatsPer100g = 0.1),

        // Vrat Carbs
        FoodItemEntity(name = "Kuttu / Singhara Roti", category = FoodCategory.CARB_VRAT, caloriesPer100g = 310.0, proteinPer100g = 10.5, carbsPer100g = 62.0, fatsPer100g = 2.8),
        FoodItemEntity(name = "Sabudana Khichdi", category = FoodCategory.CARB_VRAT, caloriesPer100g = 215.0, proteinPer100g = 3.2, carbsPer100g = 38.0, fatsPer100g = 5.8),

        // Dairy & Healthy Fats
        FoodItemEntity(name = "Toned / Full-Cream Milk", category = FoodCategory.DAIRY_SIDE, caloriesPer100g = 65.0, proteinPer100g = 3.3, carbsPer100g = 4.8, fatsPer100g = 3.5),
        FoodItemEntity(name = "Fresh Curd (Dahi)", category = FoodCategory.DAIRY_SIDE, caloriesPer100g = 62.0, proteinPer100g = 3.5, carbsPer100g = 4.7, fatsPer100g = 3.2),
        FoodItemEntity(name = "Natural Peanut Butter", category = FoodCategory.HEALTHY_FAT, caloriesPer100g = 588.0, proteinPer100g = 25.0, carbsPer100g = 20.0, fatsPer100g = 50.0),
        FoodItemEntity(name = "Soaked Almonds & Walnuts", category = FoodCategory.HEALTHY_FAT, caloriesPer100g = 610.0, proteinPer100g = 19.0, carbsPer100g = 18.0, fatsPer100g = 54.0),

        // Seeds and dry fruits selected by the user as daily plan add-ons.
        FoodItemEntity(name = "Chia Seeds", category = FoodCategory.SEEDS, caloriesPer100g = 486.0, proteinPer100g = 16.5, carbsPer100g = 42.1, fatsPer100g = 30.7),
        FoodItemEntity(name = "Flax Seeds", category = FoodCategory.SEEDS, caloriesPer100g = 534.0, proteinPer100g = 18.3, carbsPer100g = 28.9, fatsPer100g = 42.2),
        FoodItemEntity(name = "Pumpkin Seeds", category = FoodCategory.SEEDS, caloriesPer100g = 559.0, proteinPer100g = 30.2, carbsPer100g = 10.7, fatsPer100g = 49.0),
        FoodItemEntity(name = "Sunflower Seeds", category = FoodCategory.SEEDS, caloriesPer100g = 584.0, proteinPer100g = 20.8, carbsPer100g = 20.0, fatsPer100g = 51.5),
        FoodItemEntity(name = "Sesame Seeds", category = FoodCategory.SEEDS, caloriesPer100g = 573.0, proteinPer100g = 17.7, carbsPer100g = 23.5, fatsPer100g = 49.7),
        FoodItemEntity(name = "Almonds", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 579.0, proteinPer100g = 21.2, carbsPer100g = 21.6, fatsPer100g = 49.9),
        FoodItemEntity(name = "Walnuts", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 654.0, proteinPer100g = 15.2, carbsPer100g = 13.7, fatsPer100g = 65.2),
        FoodItemEntity(name = "Cashews", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 553.0, proteinPer100g = 18.2, carbsPer100g = 30.2, fatsPer100g = 43.9),
        FoodItemEntity(name = "Pistachios", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 562.0, proteinPer100g = 20.2, carbsPer100g = 27.2, fatsPer100g = 45.3),
        FoodItemEntity(name = "Raisins", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 299.0, proteinPer100g = 3.1, carbsPer100g = 79.2, fatsPer100g = 0.5),
        FoodItemEntity(name = "Dates", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 282.0, proteinPer100g = 2.5, carbsPer100g = 75.0, fatsPer100g = 0.4),
        FoodItemEntity(name = "Dried Figs", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 249.0, proteinPer100g = 3.3, carbsPer100g = 63.9, fatsPer100g = 0.9),
        FoodItemEntity(name = "Dried Apricots", category = FoodCategory.DRY_FRUIT, caloriesPer100g = 241.0, proteinPer100g = 3.4, carbsPer100g = 62.6, fatsPer100g = 0.5),

        // Supplements (100% Vegetarian)
        FoodItemEntity(name = "Whey Protein Concentrate", category = FoodCategory.SUPPLEMENT, caloriesPer100g = 385.0, proteinPer100g = 76.0, carbsPer100g = 8.5, fatsPer100g = 5.0),
        FoodItemEntity(name = "Creatine Monohydrate", category = FoodCategory.SUPPLEMENT, caloriesPer100g = 0.0, proteinPer100g = 0.0, carbsPer100g = 0.0, fatsPer100g = 0.0)
    )
}
