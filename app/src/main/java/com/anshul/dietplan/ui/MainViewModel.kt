package com.anshul.dietplan.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anshul.dietplan.data.local.DietDao
import com.anshul.dietplan.data.local.DailyLogEntity
import com.anshul.dietplan.data.local.MealSwapEntity
import com.anshul.dietplan.data.local.WaterIntakeEntity
import com.anshul.dietplan.domain.usecase.MealTracking
import com.anshul.dietplan.domain.usecase.TrackedDay
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.collectLatest
import com.anshul.dietplan.data.local.SeedFoods
import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.data.panchang.FestivalRegistry
import com.anshul.dietplan.data.panchang.OnlinePanchangRepository
import com.anshul.dietplan.data.panchang.toPanchangDayInfo
import com.anshul.dietplan.data.repository.ActivityLevel
import com.anshul.dietplan.data.repository.FitnessGoal
import com.anshul.dietplan.data.repository.UserPreferencesRepository
import com.anshul.dietplan.data.repository.UserProfileState
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.domain.usecase.EvaluatePanchangDayUseCase
import com.anshul.dietplan.domain.usecase.GenerateDailyDietUseCase
import com.anshul.dietplan.domain.usecase.MacroCalculatorUseCase
import com.anshul.dietplan.domain.usecase.ResolvedDayDiet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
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
    val panchangUpdatedAt: Long? = null
)

class MainViewModel(
    private val prefsRepo: UserPreferencesRepository,
    private val dietDao: DietDao
) : ViewModel() {

    private val evaluatePanchang = EvaluatePanchangDayUseCase()
    private val macroCalculator = MacroCalculatorUseCase()
    private val generateDiet = GenerateDailyDietUseCase()
    private val onlinePanchang = OnlinePanchangRepository()

    private val selectedDateFlow = MutableStateFlow(LocalDate.now())

    init {
        viewModelScope.launch {
            dietDao.seedIfEmpty()
        }
        viewModelScope.launch {
            combine(selectedDateFlow, prefsRepo.userStateFlow) { date, profile ->
                date to profile
            }.collectLatest { (date, profile) ->
                val cached = dietDao.getPanchang(date.toString(), profile.panchangLocationKey)
                val cacheExpired = cached == null ||
                    System.currentTimeMillis() - cached.fetchedAt > 12L * 60L * 60L * 1000L
                if (cacheExpired) {
                    runCatching {
                        onlinePanchang.fetch(
                            date = date,
                            locationKey = profile.panchangLocationKey,
                            locationName = profile.locationName,
                            latitude = profile.latitude,
                            longitude = profile.longitude
                        )
                    }.onSuccess { dietDao.savePanchang(it) }
                }
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DietUiState> = selectedDateFlow.flatMapLatest { date ->
        prefsRepo.userStateFlow.flatMapLatest { profile ->
            combine(
                dietDao.observeAllFoods(),
                dietDao.observeLogs(date.toString()),
                dietDao.observeSwaps(date.toString()),
                dietDao.observePanchangForDate(date.toString()),
                dietDao.observeWaterIntake(date.toString())
            ) { foods, logs, swaps, panchangRows, water ->
                val activeFoods = foods.ifEmpty { SeedFoods.INITIAL_FOODS }
                val rules = profile.toPanchangRules()
                val cachedPanchang = panchangRows.firstOrNull {
                    it.locationKey == profile.panchangLocationKey
                }
                val panchang = cachedPanchang?.toPanchangDayInfo()
                    ?: AstronomicalTithiCalculator.getPanchangForDate(date)
                val (resolvedDiet, reason) = evaluatePanchang(panchang, rules)
                val targetMacros = macroCalculator(profile)

                val plan = generateDiet(
                    panchang = panchang,
                    resolvedDiet = resolvedDiet,
                    statusReason = reason,
                    target = targetMacros,
                    includeSupplements = profile.includeSupplements,
                    foods = activeFoods,
                    selectedFoodAdditions = profile.selectedFoodAdditions
                )

                val upcoming = (0L..13L).map { offset ->
                    val d = LocalDate.now().plusDays(offset)
                    val p = AstronomicalTithiCalculator.getPanchangForDate(d)
                    val (mode, r) = evaluatePanchang(p, rules)
                    UpcomingDayPreview(
                        date = d,
                        tithiName = p.tithiName,
                        festivalName = FestivalRegistry.getFestivalName(d),
                        resolvedDiet = mode,
                        reason = r
                    )
                }

                DietUiState(
                    selectedDate = date,
                    profile = profile,
                    day = MealTracking(activeFoods).resolve(
                        plan, logs.associate { it.slot to it.meal() }, swaps
                    ),
                    upcomingDays = upcoming,
                    waterIntakeMl = water?.milliliters ?: 0,
                    panchangIsOnline = cachedPanchang != null,
                    panchangUpdatedAt = cachedPanchang?.fetchedAt
                )
            }
        }
    }    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DietUiState()
    )

    fun setAlerts(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAlerts(enabled) }
    }

    fun addWater(amountMl: Int) {
        val date = uiState.value.selectedDate.toString()
        if (uiState.value.selectedDate != LocalDate.now()) return
        viewModelScope.launch {
            val next = (uiState.value.waterIntakeMl + amountMl).coerceIn(0, 20_000)
            dietDao.saveWaterIntake(WaterIntakeEntity(date, next))
        }
    }

    fun setWaterGoal(goalMl: Int) {
        viewModelScope.launch { prefsRepo.updateWaterGoal(goalMl) }
    }

    fun saveProfileName(name: String) {
        viewModelScope.launch { prefsRepo.updateDisplayName(name) }
    }

    fun updateFoodPreferences(selected: Set<String>) {
        viewModelScope.launch { prefsRepo.updateFoodPreferences(selected) }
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

    fun toggleWeekdayRestriction(day: DayOfWeek) {
        val current = uiState.value.profile
        val updatedDays = if (day in current.restrictedWeekdays) {
            current.restrictedWeekdays - day
        } else {
            current.restrictedWeekdays + day
        }
        viewModelScope.launch {
            prefsRepo.updatePanchangRules(
                baseDietType = current.baseDietType,
                restrictedWeekdays = updatedDays,
                vegOnEkadashi = current.vegOnEkadashi,
                falahariOnEkadashi = current.falahariOnEkadashi,
                vegOnPradosh = current.vegOnPradosh,
                vegOnPurnima = current.vegOnPurnima,
                vegOnAmavasya = current.vegOnAmavasya,
                vegOnFestivals = current.vegOnFestivals
            )
        }
    }

    fun updateRules(
        baseDietType: BaseDietType = uiState.value.profile.baseDietType,
        vegOnEkadashi: Boolean = uiState.value.profile.vegOnEkadashi,
        falahariOnEkadashi: Boolean = uiState.value.profile.falahariOnEkadashi,
        vegOnPradosh: Boolean = uiState.value.profile.vegOnPradosh,
        vegOnPurnima: Boolean = uiState.value.profile.vegOnPurnima,
        vegOnAmavasya: Boolean = uiState.value.profile.vegOnAmavasya,
        vegOnFestivals: Boolean = uiState.value.profile.vegOnFestivals
    ) {
        val current = uiState.value.profile
        viewModelScope.launch {
            prefsRepo.updatePanchangRules(
                baseDietType = baseDietType,
                restrictedWeekdays = current.restrictedWeekdays,
                vegOnEkadashi = vegOnEkadashi,
                falahariOnEkadashi = falahariOnEkadashi,
                vegOnPradosh = vegOnPradosh,
                vegOnPurnima = vegOnPurnima,
                vegOnAmavasya = vegOnAmavasya,
                vegOnFestivals = vegOnFestivals
            )
        }
    }

    fun saveProfile(
        heightCm: Int,
        weightKg: Int,
        age: Int,
        activityLevel: ActivityLevel,
        goal: FitnessGoal,
        includeSupplements: Boolean
    ) {
        viewModelScope.launch {
            prefsRepo.updateProfile(
                heightCm = heightCm,
                weightKg = weightKg,
                age = age,
                activityLevel = activityLevel,
                goal = goal,
                includeSupplements = includeSupplements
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