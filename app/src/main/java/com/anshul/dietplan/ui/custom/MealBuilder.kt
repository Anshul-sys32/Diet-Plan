package com.anshul.dietplan.ui.custom

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.data.local.FoodItemEntity
import com.anshul.dietplan.domain.usecase.CustomPlan
import com.anshul.dietplan.domain.usecase.DraftItem
import com.anshul.dietplan.domain.usecase.DraftMeal
import com.anshul.dietplan.domain.usecase.portion
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.SectionCard
import java.util.Locale

fun starterMeals(foods: List<FoodItemEntity>) = listOf(
    DraftMeal(title = "Breakfast", time = "8:00 AM", items = listOf(DraftItem(foods.firstOrNull()?.name.orEmpty())))
)

/** Totals and meal editors, shared by the custom plan maker and the calorie calculator. */
fun LazyListScope.mealBuilder(
    meals: List<DraftMeal>,
    foods: List<FoodItemEntity>,
    showMealDetails: Boolean = true,
    onChange: (List<DraftMeal>) -> Unit
) {
    item { TotalsHero(meals, foods) }
    item { MicronutrientCard(meals, foods) }
    itemsIndexed(meals, key = { _, meal -> meal.id }) { index, meal ->
        MealEditor(
            meal = meal,
            foods = foods,
            canDelete = meals.size > 1,
            showMealDetails = showMealDetails,
            onChange = { changed -> onChange(meals.toMutableList().also { it[index] = changed }) },
            onDelete = { onChange(meals.filterIndexed { i, _ -> i != index }) }
        )
    }
    item {
        OutlinedButton(
            onClick = {
                onChange(meals + DraftMeal(title = "Meal ${meals.size + 1}",
                    items = listOf(DraftItem(foods.firstOrNull()?.name.orEmpty()))))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add meal")
        }
    }
}

@Composable
private fun TotalsHero(meals: List<DraftMeal>, foods: List<FoodItemEntity>) {
    val items = CustomPlan.meals(meals, foods).flatMap { it.items }
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(Color(0xFF123F36), Color(0xFF26704F))),
                MaterialTheme.shapes.large
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("Total", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            Text("${items.sumOf { it.calories }} kcal", color = Color.White,
                style = MaterialTheme.typography.headlineMedium)
        }
        Row {
            listOf(
                "Protein" to items.sumOf { it.protein },
                "Carbs" to items.sumOf { it.carbs },
                "Fat" to items.sumOf { it.fats }
            ).forEach { (label, grams) ->
                Column(Modifier.weight(1f)) {
                    Text("$grams g", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Text(label, color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun MicronutrientCard(meals: List<DraftMeal>, foods: List<FoodItemEntity>) {
    var total = Micro()
    var missingGrams = 0
    CustomPlan.meals(meals, foods).flatMap { it.items }.forEach { item ->
        val per100 = micros[item.foodName]
        if (per100 == null) missingGrams += item.grams
        else {
            val f = item.grams / 100.0
            total += Micro(per100.fibre * f, per100.calcium * f, per100.iron * f,
                per100.potassium * f, per100.sodium * f, per100.vitaminC * f, true)
        }
    }
    SectionCard(title = "Micronutrients", subtitle = "Estimates from generic food profiles.") {
        listOf(
            Triple("Fibre", total.fibre, "g"), Triple("Calcium", total.calcium, "mg"),
            Triple("Iron", total.iron, "mg"), Triple("Potassium", total.potassium, "mg"),
            Triple("Sodium", total.sodium, "mg"), Triple("Vitamin C", total.vitaminC, "mg")
        ).forEach { (label, value, unit) ->
            Row {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(String.format(Locale.getDefault(), "%.1f %s", value, unit),
                    style = MaterialTheme.typography.labelLarge)
            }
        }
        if (missingGrams > 0) Hint("$missingGrams g of food has no micronutrient data and is not counted here.")
    }
}

@Composable
private fun MealEditor(
    meal: DraftMeal,
    foods: List<FoodItemEntity>,
    canDelete: Boolean,
    showMealDetails: Boolean,
    onChange: (DraftMeal) -> Unit,
    onDelete: () -> Unit
) {
    var picking by remember { mutableStateOf<Int?>(null) }
    val calories = CustomPlan.meals(listOf(meal), foods).sumOf { it.totalCalories }
    fun setItem(index: Int, item: DraftItem) =
        onChange(meal.copy(items = meal.items.toMutableList().also { it[index] = item }))

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$calories kcal", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            IconButton(onClick = onDelete, enabled = canDelete) {
                Icon(Icons.Outlined.Delete, "Delete meal")
            }
        }
        if (showMealDetails) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(meal.title, { onChange(meal.copy(title = it.take(50))) },
                    label = { Text("Meal name") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(meal.time, { onChange(meal.copy(time = it.take(30))) },
                    label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1f))
            }
        }
        meal.items.forEachIndexed { index, row ->
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { picking = index },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(row.food.ifBlank { "Choose food" }, Modifier.fillMaxWidth())
                }
                OutlinedTextField(
                    value = row.grams,
                    onValueChange = { setItem(index, row.copy(grams = it.filter(Char::isDigit).take(4))) },
                    suffix = { Text("g") },
                    isError = row.validGrams == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(96.dp)
                )
                IconButton(
                    onClick = { onChange(meal.copy(items = meal.items.filterIndexed { i, _ -> i != index })) },
                    enabled = meal.items.size > 1
                ) { Icon(Icons.Outlined.Close, "Remove food") }
            }
            val food = foods.firstOrNull { it.name == row.food }
            val grams = row.validGrams
            if (grams == null) Hint("Enter 1–3000 g.")
            else if (food != null) {
                val x = food.portion(grams)
                Hint("${x.calories} kcal · P ${x.protein} g · C ${x.carbs} g · F ${x.fats} g")
            }
        }
        TextButton(onClick = {
            onChange(meal.copy(items = meal.items + DraftItem(foods.firstOrNull()?.name.orEmpty())))
        }) {
            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add food")
        }
    }

    picking?.let { index ->
        FoodPicker(foods, onDismiss = { picking = null }) { name ->
            meal.items.getOrNull(index)?.let { setItem(index, it.copy(food = name)) }
            picking = null
        }
    }
}

@Composable
private fun FoodPicker(foods: List<FoodItemEntity>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = foods.filter { it.name.contains(query.trim(), ignoreCase = true) }.sortedBy { it.name }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose food") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text("Search") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(matches, key = { it.id.toString() + it.name }) { food ->
                        Column(
                            Modifier.fillMaxWidth().clickable { onPick(food.name) }.padding(vertical = 10.dp)
                        ) {
                            Text(food.name, style = MaterialTheme.typography.bodyMedium)
                            Hint("${food.caloriesPer100g.toInt()} kcal per 100 g")
                        }
                    }
                }
                if (matches.isEmpty()) Hint("No matching food.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
