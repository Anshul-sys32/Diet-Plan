package com.anshul.dietplan.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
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

enum class PanchangLocationMode { MANUAL, DEVICE }

enum class Sex(val label: String, val bmrOffset: Double) {
    MALE("Male", 5.0),
    FEMALE("Female", -161.0)
}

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
    val displayName: String = "",
    val selectedFoodAdditions: Set<String> = emptySet(),
    val dailyWaterGoalMl: Int = 2500,
    val locationMode: PanchangLocationMode = PanchangLocationMode.MANUAL,
    val locationName: String = "Meerut, Uttar Pradesh",
    val latitude: Double = 28.9845,
    val longitude: Double = 77.7064,
    val heightCm: Int = 180, // ~5'11"
    val weightKg: Int = 53,
    val age: Int = 22,
    val activityLevel: ActivityLevel = ActivityLevel.ACTIVE,
    val goal: FitnessGoal = FitnessGoal.LEAN_BULK,
    val includeSupplements: Boolean = true,
    val sex: Sex = Sex.MALE,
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
    val vegOnFestivals: Boolean = true,
    val customPlanJson: String = "[]"
) {
    val panchangLocationKey: String
        get() = "${locationMode.name}:${latitude}:${longitude}"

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
        val SEX = stringPreferencesKey("sex")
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
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val SELECTED_FOODS = stringSetPreferencesKey("selected_food_additions")
        val WATER_GOAL = intPreferencesKey("daily_water_goal_ml")
        val LOCATION_MODE = stringPreferencesKey("panchang_location_mode")
        val LOCATION_NAME = stringPreferencesKey("panchang_location_name")
        val LOCATION_LAT = doublePreferencesKey("panchang_location_lat")
        val LOCATION_LON = doublePreferencesKey("panchang_location_lon")
        val CUSTOM_PLAN = stringPreferencesKey("custom_plan_json")
        val CUSTOM_PLAN = stringPreferencesKey("custom_plan_json")
    }

    val userStateFlow: Flow<UserProfileState> = context.dataStore.data.map(::toProfile)

    private fun toProfile(prefs: Preferences): UserProfileState {
        val defaultDays = setOf("TUESDAY", "THURSDAY", "SATURDAY")
        val days = (prefs[Keys.RESTRICTED_DAYS] ?: defaultDays)
            .mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }
            .toSet()

        return UserProfileState(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            selectedFoodAdditions = prefs[Keys.SELECTED_FOODS] ?: emptySet(),
            dailyWaterGoalMl = (prefs[Keys.WATER_GOAL] ?: 2500).coerceIn(500, 8000),
            locationMode = runCatching {
                PanchangLocationMode.valueOf(prefs[Keys.LOCATION_MODE] ?: "MANUAL")
            }.getOrDefault(PanchangLocationMode.MANUAL),
            locationName = prefs[Keys.LOCATION_NAME] ?: "Meerut, Uttar Pradesh",
            latitude = prefs[Keys.LOCATION_LAT] ?: 28.9845,
            longitude = prefs[Keys.LOCATION_LON] ?: 77.7064,
            heightCm = prefs[Keys.HEIGHT_CM] ?: 180,
            weightKg = prefs[Keys.WEIGHT_KG] ?: 53,
            age = prefs[Keys.AGE] ?: 22,
            activityLevel = enumOr(prefs[Keys.ACTIVITY], ActivityLevel.ACTIVE),
            goal = enumOr(prefs[Keys.GOAL], FitnessGoal.LEAN_BULK),
            includeSupplements = prefs[Keys.SUPPLEMENTS] ?: true,
            sex = enumOr(prefs[Keys.SEX], Sex.MALE),
            baseDietType = enumOr(prefs[Keys.BASE_DIET], BaseDietType.PANCHANG_FLEX),
            restrictedWeekdays = days,
            vegOnEkadashi = prefs[Keys.EKADASHI] ?: true,
            falahariOnEkadashi = prefs[Keys.FALAHARI_EKADASHI] ?: false,
            vegOnPradosh = prefs[Keys.PRADOSH] ?: true,
            vegOnPurnima = prefs[Keys.PURNIMA] ?: true,
            vegOnAmavasya = prefs[Keys.AMAVASYA] ?: true,
            alertsEnabled = prefs[Keys.ALERTS] ?: false,
            vegOnFestivals = prefs[Keys.FESTIVALS] ?: true,
            customPlanJson = prefs[Keys.CUSTOM_PLAN] ?: "[]"
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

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
        includeSupplements: Boolean,
        sex: Sex
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HEIGHT_CM] = heightCm
            prefs[Keys.WEIGHT_KG] = weightKg
            prefs[Keys.AGE] = age
            prefs[Keys.ACTIVITY] = activityLevel.name
            prefs[Keys.GOAL] = goal.name
            prefs[Keys.SUPPLEMENTS] = includeSupplements
            prefs[Keys.SEX] = sex.name
        }
    }

    suspend fun updateDisplayName(name: String) {
        context.dataStore.edit { it[Keys.DISPLAY_NAME] = name.trim().take(60) }
    }

    suspend fun updateFoodPreferences(selectedFoods: Set<String>) {
        val supported = setOf(
            "Chia Seeds", "Flax Seeds", "Pumpkin Seeds", "Sunflower Seeds", "Sesame Seeds",
            "Almonds", "Walnuts", "Cashews", "Pistachios", "Raisins", "Dates",
            "Dried Figs", "Dried Apricots"
        )
        context.dataStore.edit { it[Keys.SELECTED_FOODS] = selectedFoods.intersect(supported) }
    }

    suspend fun updateWaterGoal(goalMl: Int) {
        context.dataStore.edit { it[Keys.WATER_GOAL] = goalMl.coerceIn(500, 8000) }
    }

    suspend fun setManualLocation(name: String, latitude: Double, longitude: Double) {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCATION_MODE] = PanchangLocationMode.MANUAL.name
            prefs[Keys.LOCATION_NAME] = name.take(100)
            prefs[Keys.LOCATION_LAT] = latitude
            prefs[Keys.LOCATION_LON] = longitude
        }
    }

    suspend fun setDeviceLocation(latitude: Double, longitude: Double) {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCATION_MODE] = PanchangLocationMode.DEVICE.name
            prefs[Keys.LOCATION_NAME] = "Device location"
            prefs[Keys.LOCATION_LAT] = latitude
            prefs[Keys.LOCATION_LON] = longitude
        }
    }

    /** Read and write inside one transaction so quick successive taps cannot overwrite each other. */
    suspend fun updateRules(change: (UserProfileState) -> UserProfileState) {
        context.dataStore.edit { prefs ->
            val next = change(toProfile(prefs))
            prefs[Keys.BASE_DIET] = next.baseDietType.name
            prefs[Keys.RESTRICTED_DAYS] = next.restrictedWeekdays.map { it.name }.toSet()
            prefs[Keys.EKADASHI] = next.vegOnEkadashi
            prefs[Keys.FALAHARI_EKADASHI] = next.falahariOnEkadashi
            prefs[Keys.PRADOSH] = next.vegOnPradosh
            prefs[Keys.PURNIMA] = next.vegOnPurnima
            prefs[Keys.AMAVASYA] = next.vegOnAmavasya
            prefs[Keys.FESTIVALS] = next.vegOnFestivals
        }
    }

    suspend fun saveCustomPlan(json: String) {
        context.dataStore.edit { it[Keys.CUSTOM_PLAN] = json.take(200_000) }
    }

    suspend fun toggleFoodAddition(name: String) {
        val current = userStateFlow.first().selectedFoodAdditions
        updateFoodPreferences(if (name in current) current - name else current + name)
    }
}
