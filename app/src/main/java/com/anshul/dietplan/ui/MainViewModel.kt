package com.anshul.dietplan.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anshul.dietplan.data.local.DietDao
import com.anshul.dietplan.data.local.DailyLogEntity
import com.anshul.dietplan.data.local.MealSwapEntity
import com.anshul.dietplan.data.local.FoodItemEntity
import com.anshul.dietplan.data.panchang.PanchangDayInfo
import com.anshul.dietplan.data.repository.Sex
import com.anshul.dietplan.domain.usecase.DailyDietPlan
import com.anshul.dietplan.domain.usecase.GroceryItem
import com.anshul.dietplan.domain.usecase.groceryList
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlin.coroutines.cancellation.CancellationException
import com.anshul.dietplan.domain.usecase.MealTracking
import com.anshul.dietplan.domain.usecase.TrackedDay
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.collectLatest
import com.anshul.dietplan.data.local.SeedFoods
import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.data.panchang.OnlinePanchangRepository
import com.anshul.dietplan.data.panchang.toPanchangDayInfo
import com.anshul.dietplan.data.repository.ActivityLevel
import com.anshul.dietplan.data.repository.FitnessGoal
import com.anshul.dietplan.data.repository.UserPreferencesRepository
import com.anshul.dietplan.data.repository.UserProfileState
import com.anshul.dietplan.domain.usecase.EvaluatePanchangDayUseCase
import com.anshul.dietplan.domain.usecase.GenerateDailyDietUseCase
import com.anshul.dietplan.domain.usecase.MacroCalculatorUseCase
import com.anshul.dietplan.domain.usecase.ResolvedDayDiet
import com.anshul.dietplan.domain.usecase.portion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class UpcomingDayPreview(
    val date: LocalDate,
    val tithiName: String,
    val festivalName: String?,
    val resolvedDiet: ResolvedDayDiet,
    val reason: String
)

data class DietUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val profile: UserProfileState = UserProfileState(),
    val day: TrackedDay? = null,
    val upcomingDays: List<UpcomingDayPreview> = emptyList(),
    val waterIntakeMl: Int = 0,
    val panchangIsOnline: Boolean = false,
    val panchangUpdatedAt: Long? = null,
    val today: LocalDate = LocalDate.now(),
    val grocery: List<GroceryItem> = emptyList(),
    val refreshing: Boolean = false,
    val refreshFailed: Boolean = false,
    val foods: List<FoodItemEntity> = emptyList()
)

private data class FetchState(val running: Boolean = false, val failed: Boolean = false)

class MainViewModel(
    private val prefsRepo: UserPreferencesRepository,
    private val dietDao: DietDao
) : ViewModel() {

    private val evaluatePanchang = EvaluatePanchangDayUseCase()
    private val macroCalculator = MacroCalculatorUseCase()
    private val generateDiet = GenerateDailyDietUseCase()
    private val onlinePanchang = OnlinePanchangRepository()

    private val selectedDateFlow = MutableStateFlow(LocalDate.now())
    private val todayFlow = MutableStateFlow(LocalDate.now())
    private val refreshRequests = MutableStateFlow(0)
    private val fetchState = MutableStateFlow(FetchState())

    init {
        viewModelScope.launch {
            dietDao.seedIfEmpty()
        }
        viewModelScope.launch {
            var handledRefresh = 0
            combine(
                selectedDateFlow,
                // Only a location change needs a new request, not every preference edit.
                prefsRepo.userStateFlow.distinctUntilChangedBy { it.panchangLocationKey },
                refreshRequests
            ) { date, profile, request -> Triple(date, profile, request) }
                .collectLatest { (date, profile, request) ->
                    val forced = request != handledRefresh
                    handledRefresh = request
                    fetchState.value = FetchState()
                    val cached = dietDao.getPanchang(date.toString(), profile.panchangLocationKey)
                    val fresh = cached != null &&
                        System.currentTimeMillis() - cached.fetchedAt < 12L * 60L * 60L * 1000L
                    if (fresh && !forced) return@collectLatest
                    fetchState.value = FetchState(running = true)
                    try {
                        dietDao.savePanchang(
                            onlinePanchang.fetch(
                                date = date,
                                locationKey = profile.panchangLocationKey,
                                locationName = profile.locationName,
                                latitude = profile.latitude,
                                longitude = profile.longitude
                            )
                        )
                        fetchState.value = FetchState()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        fetchState.value = FetchState(failed = true)
                    }
                }
        }
    }

    private fun planFor(
        panchang: PanchangDayInfo,
        profile: UserProfileState,
        foods: List<FoodItemEntity>
    ): DailyDietPlan {
        val (resolvedDiet, reason) = evaluatePanchang(panchang, profile.toPanchangRules())
        val generated = generateDiet(
            panchang = panchang,
            resolvedDiet = resolvedDiet,
            statusReason = reason,
            target = macroCalculator(profile),
            includeSupplements = profile.includeSupplements,
            foods = foods,
            selectedFoodAdditions = profile.selectedFoodAdditions
        )
        if (profile.baseDietType != com.anshul.dietplan.domain.usecase.BaseDietType.CUSTOM) return generated
        val customMeals = runCatching {
            val rows = org.json.JSONArray(profile.customPlanJson)
            List(rows.length()) { index ->
                val row = rows.getJSONObject(index)
                val items = row.getJSONArray("items")
                com.anshul.dietplan.domain.usecase.PlannedMeal(
                    row.optString("title", "Custom meal ${index + 1}"), row.optString("time", ""),
                    List(items.length()) { itemIndex ->
                        val item = items.getJSONObject(itemIndex)
                        val grams = item.optInt("grams", 100).coerceIn(1, 3000)
                        val food = foods.firstOrNull { it.name == item.optString("food") }
                        food?.portion(grams) ?: com.anshul.dietplan.domain.usecase.MealItem(item.optString("food"), grams, 0, 0, 0, 0)
                    }
                )
            }
        }.getOrDefault(emptyList())
        return generated.copy(resolvedDiet = ResolvedDayDiet.NON_VEG_ALLOWED, statusReason = "Custom plan · Panchang rules do not alter meals", meals = customMeals)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DietUiState> =
        combine(selectedDateFlow, todayFlow, prefsRepo.userStateFlow) { date, today, profile ->
            Triple(date, today, profile)
        }.flatMapLatest { (date, today, profile) ->
            val dayData = combine(
                dietDao.observeLogs(date.toString()),
                dietDao.observeSwaps(date.toString()),
                dietDao.observeWaterIntake(date.toString())
            ) { logs, swaps, water -> Triple(logs, swaps, water) }
            // One source for the day view and the calendar, so the two always agree.
            val from = minOf(date, today).toString()
            combine(
                dietDao.observeAllFoods(),
                dayData,
                dietDao.observePanchangFrom(from, profile.panchangLocationKey),
                fetchState
            ) { foods, (logs, swaps, water), rows, fetch ->
                val activeFoods = foods.ifEmpty { SeedFoods.INITIAL_FOODS }
                val cached = rows.associateBy { it.date }
                fun panchangFor(d: LocalDate) =
                    cached[d.toString()]?.let { runCatching { it.toPanchangDayInfo() }.getOrNull() }
                        ?: AstronomicalTithiCalculator.getPanchangForDate(d)

                val upcomingPlans = (0L..13L).map { offset ->
                    planFor(panchangFor(today.plusDays(offset)), profile, activeFoods)
                }
                val selectedRow = cached[date.toString()]

                DietUiState(
                    selectedDate = date,
                    profile = profile,
                    foods = activeFoods,
                    day = MealTracking(activeFoods).resolve(
                        planFor(panchangFor(date), profile, activeFoods),
                        logs.associate { it.slot to it.meal() },
                        swaps
                    ),
                    upcomingDays = upcomingPlans.map {
                        UpcomingDayPreview(
                            date = it.panchang.date,
                            tithiName = it.panchang.tithiName,
                            festivalName = it.festivalName,
                            resolvedDiet = it.resolvedDiet,
                            reason = it.statusReason
                        )
                    },
                    waterIntakeMl = water?.milliliters ?: 0,
                    panchangIsOnline = selectedRow != null,
                    panchangUpdatedAt = selectedRow?.fetchedAt,
                    today = today,
                    grocery = groceryList(upcomingPlans.take(7)),
                    refreshing = fetch.running,
                    refreshFailed = fetch.failed
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DietUiState()
        )

    /** Call when the app returns to the foreground, which may be on a new day. */
    fun refreshToday() {
        val now = LocalDate.now()
        if (now == todayFlow.value) return
        if (selectedDateFlow.value == todayFlow.value) selectedDateFlow.value = now
        todayFlow.value = now
    }

    fun refreshPanchang() {
        refreshRequests.value += 1
    }

    fun setAlerts(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAlerts(enabled) }
    }

    fun addWater(amountMl: Int) {
        val date = uiState.value.selectedDate
        if (date.isAfter(LocalDate.now())) return
        viewModelScope.launch { dietDao.addWater(date.toString(), amountMl) }
    }

    fun setWaterGoal(goalMl: Int) {
        viewModelScope.launch { prefsRepo.updateWaterGoal(goalMl) }
    }

    fun saveProfileName(name: String) {
        viewModelScope.launch { prefsRepo.updateDisplayName(name) }
    }

    fun toggleFood(name: String) {
        viewModelScope.launch { prefsRepo.toggleFoodAddition(name) }
    }

    fun saveCustomPlan(json: String) {\n        viewModelScope.launch { prefsRepo.saveCustomPlan(json) }\n    }\n\n    fun saveCustomPlan(json: String) {
        viewModelScope.launch { prefsRepo.saveCustomPlan(json) }
    }

    fun clearFoods() {
        viewModelScope.launch { prefsRepo.updateFoodPreferences(emptySet()) }
    }

    fun setManualLocation(name: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            prefsRepo.setManualLocation(name, latitude, longitude)
        }
    }

    fun setDeviceLocation(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            prefsRepo.setDeviceLocation(latitude, longitude)
        }
    }

    fun checkMeal(day: TrackedDay, slot: Int, checked: Boolean) {
        val date = day.plan.panchang.date
        if (date.isAfter(LocalDate.now()) || day !== uiState.value.day) return
        viewModelScope.launch {
            if (checked) dietDao.logMeal(DailyLogEntity.from(date.toString(), slot, day.plan.meals[slot]))
            else dietDao.unlogMeal(date.toString(), slot)
        }
    }

    fun swapFood(day: TrackedDay, slot: Int, index: Int, name: String) {
        if (day !== uiState.value.day) return
        val choice = day.choices[slot to index] ?: return
        if (choice.alternatives.none { it.foodName == name }) return
        viewModelScope.launch {
            dietDao.saveSwap(MealSwapEntity(day.plan.panchang.date.toString(), slot, choice.original, name))
        }
    }

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
    }

    fun shiftDate(days: Long) {
        selectedDateFlow.value = selectedDateFlow.value.plusDays(days)
    }

    fun updateRules(change: (UserProfileState) -> UserProfileState) {
        viewModelScope.launch { prefsRepo.updateRules(change) }
    }

    fun saveProfile(
        heightCm: Int,
        weightKg: Int,
        age: Int,
        activityLevel: ActivityLevel,
        goal: FitnessGoal,
        includeSupplements: Boolean,
        sex: Sex
    ) {
        viewModelScope.launch {
            prefsRepo.updateProfile(
                heightCm, weightKg, age, activityLevel, goal, includeSupplements, sex
            )
        }
    }

    class Factory(
        private val prefsRepo: UserPreferencesRepository,
        private val dietDao: DietDao
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(prefsRepo, dietDao) as T
        }
    }
}