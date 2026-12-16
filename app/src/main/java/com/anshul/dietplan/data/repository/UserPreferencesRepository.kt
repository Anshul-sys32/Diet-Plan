package com.anshul.dietplan.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anshul.dietplan.data.panchang.FestivalRegistry
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.domain.usecase.UserPanchangRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import androidx.work.ExistingWorkPolicy
import com.anshul.dietplan.notifications.PanchangAlerts
import java.time.DayOfWeek

private val Context.dataStore by preferencesDataStore(name = "user_diet_prefs")

enum class FitnessGoal(val label: String, val calorieDelta: Int) {
    LEAN_BULK("Lean Bulk (+500 kcal)", 500),
    MAINTAIN("Maintain Weight", 0),
    FAT_LOSS("Fat Loss (-400 kcal)", -400)
}

enum class ActivityLevel(val label: String, val multiplier: Double) {
    SEDENTARY("Desk / Light Walking", 1.3),
    MODERATE("Gym 3–4x / Week", 1.55),
    ACTIVE("Gym 5–6x / Week", 1.725)
}

data class UserProfileState(
    val heightCm: Int = 180, // ~5'11"
    val weightKg: Int = 53,
    val age: Int = 22,
    val activityLevel: ActivityLevel = ActivityLevel.ACTIVE,
    val goal: FitnessGoal = FitnessGoal.LEAN_BULK,
    val includeSupplements: Boolean = true,
    val baseDietType: BaseDietType = BaseDietType.PANCHANG_FLEX,
    val restrictedWeekdays: Set<DayOfWeek> = setOf(
        DayOfWeek.TUESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.SATURDAY
    ),
    val vegOnEkadashi: Boolean = true,
    val falahariOnEkadashi: Boolean = false,
    val vegOnPradosh: Boolean = true,
    val vegOnPurnima: Boolean = true,
    val vegOnAmavasya: Boolean = true,
    val alertsEnabled: Boolean = false,
    val vegOnFestivals: Boolean = true
) {
    fun toPanchangRules(): UserPanchangRules = UserPanchangRules(
        baseDietType = baseDietType,
        restrictedWeekdays = restrictedWeekdays,
        vegOnEkadashi = vegOnEkadashi,
        falahariOnEkadashi = falahariOnEkadashi,
        vegOnPradosh = vegOnPradosh,
        vegOnPurnima = vegOnPurnima,
        vegOnAmavasya = vegOnAmavasya,
        activeFestivalDates = if (vegOnFestivals) FestivalRegistry.getAllDates() else emptySet()
    )
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val HEIGHT_CM = intPreferencesKey("height_cm")
        val WEIGHT_KG = intPreferencesKey("weight_kg")
        val AGE = intPreferencesKey("age")
        val ACTIVITY = stringPreferencesKey("activity")
        val GOAL = stringPreferencesKey("goal")
        val SUPPLEMENTS = booleanPreferencesKey("supplements")
        val BASE_DIET = stringPreferencesKey("base_diet")
        val RESTRICTED_DAYS = stringSetPreferencesKey("restricted_days")
        val EKADASHI = booleanPreferencesKey("ekadashi")
        val FALAHARI_EKADASHI = booleanPreferencesKey("falahari_ekadashi")
        val PRADOSH = booleanPreferencesKey("pradosh")
        val PURNIMA = booleanPreferencesKey("purnima")
        val AMAVASYA = booleanPreferencesKey("amavasya")
        val ALERTS = booleanPreferencesKey("morning_alerts")
        val LAST_ALERT = stringPreferencesKey("last_alert_date")
        val FESTIVALS = booleanPreferencesKey("festivals")
    }

    val userStateFlow: Flow<UserProfileState> = context.dataStore.data.map { prefs ->
        val defaultDays = setOf("TUESDAY", "THURSDAY", "SATURDAY")
        val days = (prefs[Keys.RESTRICTED_DAYS] ?: defaultDays)
            .mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
            .toSet()

        UserProfileState(
            heightCm = prefs[Keys.HEIGHT_CM] ?: 180,
            weightKg = prefs[Keys.WEIGHT_KG] ?: 53,
            age = prefs[Keys.AGE] ?: 22,
            activityLevel = prefs[Keys.ACTIVITY]?.let { ActivityLevel.valueOf(it) } ?: ActivityLevel.ACTIVE,
            goal = prefs[Keys.GOAL]?.let { FitnessGoal.valueOf(it) } ?: FitnessGoal.LEAN_BULK,
            includeSupplements = prefs[Keys.SUPPLEMENTS] ?: true,
            baseDietType = prefs[Keys.BASE_DIET]?.let { BaseDietType.valueOf(it) } ?: BaseDietType.PANCHANG_FLEX,
            restrictedWeekdays = days,
            vegOnEkadashi = prefs[Keys.EKADASHI] ?: true,
            falahariOnEkadashi = prefs[Keys.FALAHARI_EKADASHI] ?: false,
            vegOnPradosh = prefs[Keys.PRADOSH] ?: true,
            vegOnPurnima = prefs[Keys.PURNIMA] ?: true,
            vegOnAmavasya = prefs[Keys.AMAVASYA] ?: true,
            alertsEnabled = prefs[Keys.ALERTS] ?: false,
            vegOnFestivals = prefs[Keys.FESTIVALS] ?: true
        )
    }

    suspend fun setAlerts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALERTS] = enabled }
        if (enabled) PanchangAlerts.schedule(context, ExistingWorkPolicy.KEEP)
        else PanchangAlerts.cancel(context)
    }

    suspend fun alreadyNotified(date: String) = context.dataStore.data.first()[Keys.LAST_ALERT] == date

    suspend fun markNotified(date: String) {
        context.dataStore.edit { it[Keys.LAST_ALERT] = date }
    }

    suspend fun updateProfile(
        heightCm: Int,
        weightKg: Int,
        age: Int,
        activityLevel: ActivityLevel,
        goal: FitnessGoal,
        includeSupplements: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HEIGHT_CM] = heightCm
            prefs[Keys.WEIGHT_KG] = weightKg
            prefs[Keys.AGE] = age
            prefs[Keys.ACTIVITY] = activityLevel.name
            prefs[Keys.GOAL] = goal.name
            prefs[Keys.SUPPLEMENTS] = includeSupplements
        }
    }

    suspend fun updatePanchangRules(
        baseDietType: BaseDietType,
        restrictedWeekdays: Set<DayOfWeek>,
        vegOnEkadashi: Boolean,
        falahariOnEkadashi: Boolean,
        vegOnPradosh: Boolean,
        vegOnPurnima: Boolean,
        vegOnAmavasya: Boolean,
        vegOnFestivals: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BASE_DIET] = baseDietType.name
            prefs[Keys.RESTRICTED_DAYS] = restrictedWeekdays.map { it.name }.toSet()
            prefs[Keys.EKADASHI] = vegOnEkadashi
            prefs[Keys.FALAHARI_EKADASHI] = falahariOnEkadashi
            prefs[Keys.PRADOSH] = vegOnPradosh
            prefs[Keys.PURNIMA] = vegOnPurnima
            prefs[Keys.AMAVASYA] = vegOnAmavasya
            prefs[Keys.FESTIVALS] = vegOnFestivals
        }
    }
}