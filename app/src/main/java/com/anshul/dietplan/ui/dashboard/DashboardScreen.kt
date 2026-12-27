package com.anshul.dietplan.ui.dashboard

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.domain.usecase.TrackedDay
import com.anshul.dietplan.ui.DietUiState
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.MainViewModel
import com.anshul.dietplan.ui.calculator.CalorieCalculatorActivity
import com.anshul.dietplan.ui.ScreenList
import com.anshul.dietplan.ui.SectionCard
import com.anshul.dietplan.ui.shareText
import com.anshul.dietplan.ui.theme.style
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    state: DietUiState,
    day: TrackedDay,
    viewModel: MainViewModel,
    onEditCustomPlan: () -> Unit
) {
    val context = LocalContext.current
    val plan = day.plan
    ScreenList {
        item { DateBar(state, viewModel) }
        item { DayBanner(state, day, viewModel::refreshPanchang) }
        item {
            Button(
                onClick = { context.startActivity(Intent(context, CalorieCalculatorActivity::class.java)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                Icon(Icons.Outlined.Calculate, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Calculate Calorie")
            }
        }
        item { NutritionCard(day) }
        item { WaterCard(state, viewModel::addWater) }
        item { MealsHeader(day) }
        if (plan.meals.isEmpty()) {
            item {
                SectionCard(title = "No custom meals yet", subtitle = "Build your plan to see it here.") {
                    FilledTonalButton(onClick = onEditCustomPlan) { Text("Build my plan") }
                }
            }
        }
        itemsIndexed(plan.meals) { slot, _ ->
            MealCard(day, slot, state.today, viewModel::checkMeal, viewModel::swapFood)
        }
        item { Hint("Nutrition values are estimates and not medical advice.") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateBar(state: DietUiState, viewModel: MainViewModel) {
    var picking by remember { mutableStateOf(false) }
    val date = state.selectedDate
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { viewModel.shiftDate(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day")
        }
        TextButton(onClick = { picking = true }, modifier = Modifier.weight(1f)) {
            Text(
                (if (date == state.today) "Today · " else "") +
                    date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")),
                style = MaterialTheme.typography.titleMedium
            )
        }
        IconButton(onClick = { viewModel.shiftDate(1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day")
        }
    }
    if (date != state.today) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AssistChip(onClick = { viewModel.selectDate(state.today) }, label = { Text("Back to today") })
        }
    }
    if (picking) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let {
                        viewModel.selectDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    picking = false
                }) { Text("Show day") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun DayBanner(state: DietUiState, day: TrackedDay, onRefresh: () -> Unit) {
    val plan = day.plan
    val style = plan.resolvedDiet.style()
    val soft = Color.White.copy(alpha = 0.85f)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(style.start, style.end)), MaterialTheme.shapes.large)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(plan.panchang.tithiName, color = soft, style = MaterialTheme.typography.labelLarge)
        Text(style.label, color = Color.White, style = MaterialTheme.typography.headlineMedium)
        plan.festivalName?.let {
            Text(it, color = Color(0xFFFFE2A8), style = MaterialTheme.typography.titleMedium)
        }
        Text(plan.statusReason, color = soft, style = MaterialTheme.typography.bodyMedium)
        val details = listOfNotNull(
            plan.panchang.nakshatraName?.let { "Nakshatra: $it" },
            plan.panchang.yogaName?.let { "Yoga: $it" },
            plan.panchang.karanaName?.let { "Karana: $it" },
            plan.panchang.sunriseLocalTime?.let { "Sunrise: $it" }
        )
        if (details.isNotEmpty()) {
            Text(details.joinToString("  ·  "), color = soft, style = MaterialTheme.typography.bodySmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val source = when {
                state.refreshing -> "Updating Panchang…"
                state.panchangIsOnline -> "Online Panchang"
                state.refreshFailed -> "Offline estimate · update failed"
                else -> "Offline estimate"
            }
            Text(
                "${state.profile.locationName} · $source",
                Modifier.weight(1f),
                color = soft,
                style = MaterialTheme.typography.labelSmall
            )
            IconButton(onClick = onRefresh, enabled = !state.refreshing) {
                Icon(Icons.Outlined.Refresh, "Refresh Panchang", tint = Color.White)
            }
        }
    }
}

@Composable
private fun NutritionCard(day: TrackedDay) {
    val plan = day.plan
    val target = plan.targetMacros
    val eaten = day.completed.flatMap { plan.meals[it].items }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CalorieRing(day.eatenCalories, target.calories)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MacroBar("Protein", day.eatenProtein, target.proteinGrams, MaterialTheme.colorScheme.primary)
                MacroBar("Carbs", eaten.sumOf { it.carbs }, target.carbsGrams, MaterialTheme.colorScheme.secondary)
                MacroBar("Fat", eaten.sumOf { it.fats }, target.fatsGrams, MaterialTheme.colorScheme.tertiary)
            }
        }
        HorizontalDivider()
        Hint(
            "Menu provides ${plan.plannedCalories} kcal · ${plan.plannedProtein} g protein · " +
                "${plan.plannedCarbs} g carbs · ${plan.plannedFats} g fat"
        )
    }
}

@Composable
private fun CalorieRing(eaten: Int, target: Int) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val progress = MaterialTheme.colorScheme.primary
    val fraction = (eaten.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 11.dp.toPx()
            val arc = Size(size.width - width, size.height - width)
            val corner = Offset(width / 2, width / 2)
            drawArc(track, 0f, 360f, false, corner, arc, style = Stroke(width))
            drawArc(progress, -90f, 360f * fraction, false, corner, arc,
                style = Stroke(width, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$eaten", style = MaterialTheme.typography.headlineSmall)
            Hint("of $target kcal")
        }
    }
}

@Composable
private fun MacroBar(label: String, eaten: Int, target: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text("$eaten / $target g", style = MaterialTheme.typography.labelMedium)
        }
        LinearProgressIndicator(
            progress = { (eaten.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = color
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaterCard(state: DietUiState, onAdd: (Int) -> Unit) {
    val goal = state.profile.dailyWaterGoalMl
    val future = state.selectedDate.isAfter(state.today)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WaterDrop, null, tint = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.width(8.dp))
            Text("Water", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("${state.waterIntakeMl} / $goal ml", style = MaterialTheme.typography.labelLarge)
        }
        LinearProgressIndicator(
            progress = { (state.waterIntakeMl.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.tertiary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(150, 250, 500).forEach { amount ->
                FilledTonalButton(onClick = { onAdd(amount) }, enabled = !future) { Text("+$amount ml") }
            }
            TextButton(onClick = { onAdd(-250) }, enabled = !future && state.waterIntakeMl > 0) {
                Text("−250 ml")
            }
        }
    }
}

@Composable
private fun MealsHeader(day: TrackedDay) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Meals", style = MaterialTheme.typography.titleLarge)
            Hint("${day.completed.size} of ${day.plan.meals.size} eaten")
        }
        TextButton(onClick = {
            val text = buildString {
                appendLine("Meal plan for ${day.plan.panchang.date} (${day.plan.resolvedDiet.style().label})")
                day.plan.meals.forEach { meal ->
                    appendLine()
                    appendLine("${meal.slotTitle} · ${meal.timing}")
                    meal.items.forEach { appendLine("• ${it.foodName}: ${it.grams} g") }
                }
            }
            shareText(context, "My meal plan", text)
        }) {
            Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Share")
        }
    }
}

@Composable
private fun MealCard(
    day: TrackedDay,
    slot: Int,
    today: java.time.LocalDate,
    onCheck: (TrackedDay, Int, Boolean) -> Unit,
    onSwap: (TrackedDay, Int, Int, String) -> Unit
) {
    val meal = day.plan.meals[slot]
    val checked = slot in day.completed
    val future = day.plan.panchang.date.isAfter(today)
    var swapping by remember(day, slot) { mutableStateOf<Int?>(null) }
    SectionCard {
        Row(
            Modifier.fillMaxWidth().toggleable(
                value = checked, enabled = !future, role = Role.Checkbox,
                onValueChange = { onCheck(day, slot, it) }
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(meal.slotTitle.substringAfter(". "), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${meal.timing} · ${meal.totalCalories} kcal · ${meal.totalProtein} g protein",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                if (checked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = if (checked) "Eaten" else "Mark as eaten",
                tint = when {
                    checked -> MaterialTheme.colorScheme.primary
                    future -> MaterialTheme.colorScheme.outlineVariant
                    else -> MaterialTheme.colorScheme.outline
                },
                modifier = Modifier.padding(start = 12.dp).size(32.dp)
            )
        }
        HorizontalDivider()
        meal.items.forEachIndexed { index, item ->
            val swappable = day.choices.containsKey(slot to index)
            val action = if (swappable) Modifier.clickable(onClickLabel = "Swap ${item.foodName}") {
                swapping = index
            } else Modifier
            Row(
                Modifier.fillMaxWidth().then(action).heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.foodName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Hint("${item.grams} g · ${item.calories} kcal · ${item.protein} g protein")
                }
                if (swappable) {
                    Icon(Icons.Outlined.SwapHoriz, "Swap", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    val index = swapping ?: return
    val choice = day.choices[slot to index] ?: return
    val current = meal.items[index]
    AlertDialog(
        onDismissRequest = { swapping = null },
        title = { Text("Swap ${current.foodName}") },
        text = {
            Column {
                Text("Each option keeps ${current.protein} g of protein. Calories may change.")
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(choice.alternatives) { item ->
                        Column(Modifier.fillMaxWidth().clickable {
                            swapping = null
                            onSwap(day, slot, index, item.foodName)
                        }.padding(vertical = 12.dp)) {
                            Text(item.foodName, fontWeight = FontWeight.SemiBold)
                            Hint("${item.grams} g · ${item.calories} kcal")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { swapping = null }) { Text("Cancel") } }
    )
}
