package com.anshul.dietplan.ui.custom

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.domain.usecase.CustomPlan
import com.anshul.dietplan.ui.DietUiState
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.MainViewModel
import com.anshul.dietplan.ui.ScreenList

@Composable
fun CustomPlanScreen(state: DietUiState, viewModel: MainViewModel) {
    val saved = state.profile.customPlanJson
    // Null until the first edit, so the saved plan (or a starter meal) is shown.
    var draft by rememberSaveable(saved) { mutableStateOf<String?>(null) }
    val stored = remember(saved) { CustomPlan.decode(saved) }
    val starter = remember(state.foods) { starterMeals(state.foods) }
    val meals = draft?.let(CustomPlan::decode) ?: stored.ifEmpty { starter }
    val active = state.profile.baseDietType == BaseDietType.CUSTOM
    val unchanged = draft == null || draft == saved
    val complete = CustomPlan.isComplete(meals, state.foods)
    val inUse = active && unchanged && stored.isNotEmpty()

    ScreenList {
        item { Hint("Build your own day of meals. It replaces the generated menu, and Panchang rules leave it as it is.") }
        mealBuilder(meals, state.foods) { draft = CustomPlan.encode(it) }
        item {
            Button(
                onClick = { viewModel.useCustomPlan(CustomPlan.encode(meals)) },
                enabled = complete && !inUse,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (inUse) "This plan is in use" else "Save and use this plan") }
            if (!complete) Hint("Give every food a weight between 1 and 3000 g.")
            else if (active) Hint("To go back to the generated menu, pick another diet type in Rules.")
        }
    }
}
