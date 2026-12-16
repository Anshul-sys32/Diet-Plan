package com.anshul.dietplan.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.domain.usecase.TrackedDay
import java.time.LocalDate

@Composable
fun MacroSummaryCard(day: TrackedDay) {
    val plan = day.plan
    val target = plan.targetMacros
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Meals eaten  ${day.completed.size} / ${plan.meals.size}", fontWeight = FontWeight.Bold)
            Progress("Calories", day.eatenCalories, target.calories, "kcal")
            Progress("Protein", day.eatenProtein, target.proteinGrams, "g")
            HorizontalDivider()
            Text("Full plan", style = MaterialTheme.typography.labelLarge)
            Text("${plan.plannedCalories} kcal · ${plan.plannedProtein} g protein\n" +
                "${plan.plannedCarbs} g carbs · ${plan.plannedFats} g fat",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Progress(label: String, eaten: Int, target: Int, unit: String) {
    Text("$label   $eaten / $target $unit", style = MaterialTheme.typography.bodyMedium)
    LinearProgressIndicator(
        progress = { (eaten.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun MealCard(
    day: TrackedDay,
    slot: Int,
    onCheck: (TrackedDay, Int, Boolean) -> Unit,
    onSwap: (TrackedDay, Int, Int, String) -> Unit
) {
    val meal = day.plan.meals[slot]
    val checked = slot in day.completed
    val future = day.plan.panchang.date.isAfter(LocalDate.now())
    var swapping by remember(day, slot) { mutableStateOf<Int?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(meal.slotTitle, fontWeight = FontWeight.Bold)
            Text("${meal.timing}  ·  ${meal.totalCalories} kcal  ·  ${meal.totalProtein} g protein",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            meal.items.forEachIndexed { index, item ->
                val swappable = day.choices.containsKey(slot to index)
                val action = if (swappable) Modifier.clickable(onClickLabel = "Swap ${item.foodName}") {
                    swapping = index
                } else Modifier
                Row(
                    Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.foodName, style = MaterialTheme.typography.bodyMedium)
                        Text("${item.grams} g · ${item.calories} kcal · ${item.protein} g protein",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (swappable) Text("Swap", Modifier.padding(start = 8.dp),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = checked, enabled = !future, role = Role.Checkbox,
                    onValueChange = { onCheck(day, slot, it) }
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = null, enabled = !future)
                Spacer(Modifier.width(10.dp))
                Text(when {
                    future -> "Available to log on the day"
                    checked -> "Eaten · Uncheck to edit"
                    else -> "Mark as eaten"
                })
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
                Text("Each portion keeps ${current.protein} g of protein. Calories may change.")
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(choice.alternatives) { item ->
                        Column(Modifier.fillMaxWidth().clickable {
                            swapping = null
                            onSwap(day, slot, index, item.foodName)
                        }.padding(vertical = 12.dp)) {
                            Text(item.foodName, fontWeight = FontWeight.SemiBold)
                            Text("${item.grams} g · ${item.calories} kcal")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { swapping = null }) { Text("Cancel") } }
    )
}
