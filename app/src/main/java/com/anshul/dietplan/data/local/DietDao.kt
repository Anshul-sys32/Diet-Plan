package com.anshul.dietplan.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class DietDao {
    @Query("SELECT * FROM food_items")
    abstract fun observeAllFoods(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items")
    abstract suspend fun getAllFoods(): List<FoodItemEntity>

    @Query("SELECT COUNT(*) FROM food_items WHERE name = :name")
    abstract suspend fun getFoodCountByName(name: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAll(foods: List<FoodItemEntity>)

    @Transaction
    open suspend fun seedIfEmpty() {
        SeedFoods.INITIAL_FOODS.forEach { food ->
            if (getFoodCountByName(food.name) == 0) insertAll(listOf(food))
        }
    }

    @Query("SELECT * FROM daily_logs WHERE date = :date")
    abstract fun observeLogs(date: String): Flow<List<DailyLogEntity>>

    @Query("SELECT * FROM meal_swaps WHERE date = :date")
    abstract fun observeSwaps(date: String): Flow<List<MealSwapEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun logMeal(log: DailyLogEntity)

    @Query("DELETE FROM daily_logs WHERE date = :date AND slot = :slot")
    abstract suspend fun unlogMeal(date: String, slot: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun saveSwap(swap: MealSwapEntity)

    @Query("SELECT * FROM panchang_cache WHERE date = :date")
    abstract fun observePanchangForDate(date: String): Flow<List<PanchangCacheEntity>>

    @Query("SELECT * FROM panchang_cache WHERE date = :date AND locationKey = :locationKey LIMIT 1")
    abstract suspend fun getPanchang(date: String, locationKey: String): PanchangCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun savePanchang(entry: PanchangCacheEntity)

    @Query("SELECT * FROM water_intake WHERE date = :date LIMIT 1")
    abstract fun observeWaterIntake(date: String): Flow<WaterIntakeEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun saveWaterIntake(entry: WaterIntakeEntity)

    @Query("SELECT milliliters FROM water_intake WHERE date = :date")
    abstract suspend fun getWaterMl(date: String): Int?

    /** Atomic, so rapid taps are all counted. */
    @Transaction
    open suspend fun addWater(date: String, amountMl: Int) {
        val total = ((getWaterMl(date) ?: 0) + amountMl).coerceIn(0, 20_000)
        saveWaterIntake(WaterIntakeEntity(date, total))
    }

    @Query("SELECT * FROM panchang_cache WHERE locationKey = :locationKey AND date >= :from")
    abstract fun observePanchangFrom(from: String, locationKey: String): Flow<List<PanchangCacheEntity>>
}
