package com.anshul.dietplan.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anshul.dietplan.data.local.DietDao
import com.anshul.dietplan.data.local.DailyLogEntity
import com.anshul.dietplan.data.local.MealSwapEntity
import com.anshul.dietplan.domain.usecase.MealTracking
import com.anshul.dietplan.domain.usecase.TrackedDay
import kotlinx.coroutines.flow.flatMapLatest
import com.anshul.dietplan.data.local.SeedFoods
import com.anshul.dietplan.data.panchang.AstronomicalTithiCalculator
import com.anshul.dietplan.data.panchang.FestivalRegistry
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
    val upcomingDays: List<UpcomingDayPreview> = emptyList()
)

class MainViewModel(
    private val prefsRepo: UserPreferencesRepository,
    private val dietDao: DietDao
) : ViewModel() {

    private val evaluatePanchang = EvaluatePanchangDayUseCase()
    private val macroCalculator = MacroCalculatorUseCase()
    private val generateDiet = GenerateDailyDietUseCase()

    private val selectedDateFlow = MutableStateFlow(LocalDate.now())

    init {
        viewModelScope.launch {
            dietDao.seedIfEmpty()
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DietUiState> = selectedDateFlow.flatMapLatest { date ->
        combine(
            prefsRepo.userStateFlow,
            dietDao.observeAllFoods(),
            dietDao.observeLogs(date.toString()),
            dietDao.observeSwaps(date.toString())
        ) { profile, foods, logs, swaps ->
            val activeFoods = foods.ifEmpty { SeedFoods.INITIAL_FOODS }
            val rules = profile.toPanchangRules()
            val panchang = AstronomicalTithiCalculator.getPanchangForDate(date)
            val (resolvedDiet, reason) = evaluatePanchang(panchang, rules)
            val targetMacros = macroCalculator(profile)

            val plan = generateDiet(
                panchang = panchang,
                resolvedDiet = resolvedDiet,
                statusReason = reason,
                target = targetMacros,
                includeSupplements = profile.includeSupplements,
                foods = activeFoods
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
                day = MealTracking(activeFoods).resolve(plan, logs.associate { it.slot to it.meal() }, swaps),
                upcomingDays = upcoming
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DietUiState()
    )

    fun setAlerts(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAlerts(enabled) }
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