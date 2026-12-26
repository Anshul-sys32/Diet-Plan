package com.anshul.dietplan.domain.usecase

import com.anshul.dietplan.data.repository.UserProfileState
import kotlin.math.roundToInt

data class MacroTarget(
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatsGrams: Int
)

class MacroCalculatorUseCase {
    operator fun invoke(profile: UserProfileState): MacroTarget {
        // Mifflin-St Jeor Equation
        val bmr = (10.0 * profile.weightKg) + (6.25 * profile.heightCm) - (5.0 * profile.age) + profile.sex.bmrOffset
        val tdee = bmr * profile.activityLevel.multiplier
        val targetCalories = (tdee + profile.goal.calorieDelta).roundToInt().coerceAtLeast(1400)

        // ~2.2g protein per kg bodyweight, capped so protein never crowds out carbs (35% of energy).
        val proteinGrams = (profile.weightKg * 2.25).roundToInt()
            .coerceAtMost((targetCalories * 0.35 / 4).toInt())
            .coerceAtLeast(60)
        val fatGrams = ((targetCalories * 0.26) / 9.0).roundToInt()
        val remainingCalories = (targetCalories - (proteinGrams * 4) - (fatGrams * 9)).coerceAtLeast(120)
        val carbGrams = (remainingCalories / 4.0).roundToInt()

        return MacroTarget(
            calories = targetCalories,
            proteinGrams = proteinGrams,
            carbsGrams = carbGrams,
            fatsGrams = fatGrams
        )
    }
}