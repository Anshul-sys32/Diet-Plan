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

    @Query("SELECT COUNT(*) FROM food_items")
    abstract suspend fun getFoodCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAll(foods: List<FoodItemEntity>)

    @Transaction
    open suspend fun seedIfEmpty() {
        if (getFoodCount() == 0) insertAll(SeedFoods.INITIAL_FOODS)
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
}
