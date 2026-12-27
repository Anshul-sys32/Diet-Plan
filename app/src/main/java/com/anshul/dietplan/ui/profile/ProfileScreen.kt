package com.anshul.dietplan.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.data.repository.ActivityLevel
import com.anshul.dietplan.data.repository.FitnessGoal
import com.anshul.dietplan.data.repository.Sex
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.domain.usecase.MacroCalculatorUseCase
import com.anshul.dietplan.ui.DietUiState
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.MainViewModel
import com.anshul.dietplan.ui.RuleSwitch
import com.anshul.dietplan.ui.ScreenList
import com.anshul.dietplan.ui.SectionCard
import java.util.Locale

private val seeds = listOf("Chia Seeds", "Flax Seeds", "Pumpkin Seeds", "Sunflower Seeds", "Sesame Seeds")
private val dryFruits = listOf(
    "Almonds", "Walnuts", "Cashews", "Pistachios", "Raisins", "Dates", "Dried Figs", "Dried Apricots"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(state: DietUiState, viewModel: MainViewModel) {
    val p = state.profile
    // Held outside the list items so scrolling does not discard unsaved edits.
    var height by rememberSaveable(p.heightCm) { mutableStateOf(p.heightCm.toString()) }
    var weight by rememberSaveable(p.weightKg) { mutableStateOf(p.weightKg.toString()) }
    var age by rememberSaveable(p.age) { mutableStateOf(p.age.toString()) }
    var sex by rememberSaveable(p.sex) { mutableStateOf(p.sex) }
    var activity by rememberSaveable(p.activityLevel) { mutableStateOf(p.activityLevel) }
    var goal by rememberSaveable(p.goal) { mutableStateOf(p.goal) }
    var supplements by rememberSaveable(p.includeSupplements) { mutableStateOf(p.includeSupplements) }
    var name by rememberSaveable(p.displayName) { mutableStateOf(p.displayName) }
    var water by rememberSaveable(p.dailyWaterGoalMl) { mutableStateOf(p.dailyWaterGoalMl.toString()) }

    val heightValue = height.toIntOrNull()?.takeIf { it in 100..250 }
    val weightValue = weight.toIntOrNull()?.takeIf { it in 30..250 }
    val ageValue = age.toIntOrNull()?.takeIf { it in 15..90 }
    val waterValue = water.toIntOrNull()?.takeIf { it in 500..8000 }
    val changed = height != p.heightCm.toString() || weight != p.weightKg.toString() ||
        age != p.age.toString() || sex != p.sex || activity != p.activityLevel ||
        goal != p.goal || supplements != p.includeSupplements

    ScreenList {
        item {
            val target = MacroCalculatorUseCase()(p)
            val bmi = p.weightKg / ((p.heightCm / 100.0) * (p.heightCm / 100.0))
            SectionCard(title = "Your daily target") {
                Text("${target.calories} kcal", style = MaterialTheme.typography.headlineMedium)
                Text("${target.proteinGrams} g protein · ${target.carbsGrams} g carbs · ${target.fatsGrams} g fat")
                Hint("BMI ${String.format(Locale.getDefault(), "%.1f", bmi)}, a rough screening number only.")
            }
        }
        item {
            SectionCard(title = "Body") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Height (cm)", height, heightValue == null, "100–250", Modifier.weight(1f)) { height = it }
                    NumberField("Weight (kg)", weight, weightValue == null, "30–250", Modifier.weight(1f)) { weight = it }
                    NumberField("Age", age, ageValue == null, "15–90", Modifier.weight(1f)) { age = it }
                }
                Text("Sex (used for the calorie estimate)", style = MaterialTheme.typography.labelLarge)
                Chips(Sex.entries, sex, { it.label }) { sex = it }
                Text("Goal", style = MaterialTheme.typography.labelLarge)
                Chips(FitnessGoal.entries, goal, { it.label }) { goal = it }
                Text("Activity", style = MaterialTheme.typography.labelLarge)
                Chips(ActivityLevel.entries, activity, { it.label }) { activity = it }
                RuleSwitch("Include whey protein and creatine", supplements) { supplements = it }
                Button(
                    onClick = {
                        viewModel.saveProfile(
                            heightValue!!, weightValue!!, ageValue!!, activity, goal, supplements, sex
                        )
                    },
                    enabled = changed && heightValue != null && weightValue != null && ageValue != null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (changed) "Save and recalculate" else "Saved") }
            }
        }
        item {
            SectionCard(title = "Seeds and dry fruits", subtitle = if (p.baseDietType == BaseDietType.CUSTOM) {
                "Not used while your custom plan is active."
            } else "Added to your evening snack.") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (seeds + dryFruits).forEach { food ->
                        FilterChip(
                            selected = food in p.selectedFoodAdditions,
                            onClick = { viewModel.toggleFood(food) },
                            label = { Text(food) }
                        )
                    }
                }
                if (p.selectedFoodAdditions.isNotEmpty()) {
                    TextButton(onClick = viewModel::clearFoods) { Text("Clear selections") }
                }
            }
        }
        item {
            SectionCard(title = "Preferences") {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                NumberField("Daily water goal (ml)", water, waterValue == null, "500–8000", Modifier.fillMaxWidth()) {
                    water = it
                }
                FilledTonalButton(
                    onClick = {
                        viewModel.saveProfileName(name.trim())
                        viewModel.setWaterGoal(waterValue!!)
                    },
                    enabled = waterValue != null &&
                        (name != p.displayName || water != p.dailyWaterGoalMl.toString()),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save preferences") }
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    invalid: Boolean,
    range: String,
    modifier: Modifier,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(4)) },
        label = { Text(label, maxLines = 1) },
        isError = invalid,
        supportingText = if (invalid) ({ Text(range) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) }
            )
        }
    }
}
