package com.anshul.dietplan.ui.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anshul.dietplan.DietApplication
import com.anshul.dietplan.data.local.SeedFoods
import com.anshul.dietplan.domain.usecase.CustomPlan
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.ScreenList
import com.anshul.dietplan.ui.custom.mealBuilder
import com.anshul.dietplan.ui.custom.starterMeals
import com.anshul.dietplan.ui.theme.DietTheme

/** A scratchpad for adding up food. It never changes the saved plan or the eaten log. */
class CalorieCalculatorActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = (application as DietApplication).database.dietDao()
        setContent {
            DietTheme {
                val flow = remember { dao.observeAllFoods() }
                val stored by flow.collectAsStateWithLifecycle(emptyList())
                val foods = stored.ifEmpty { SeedFoods.INITIAL_FOODS }
                var draft by rememberSaveable {
                    mutableStateOf(CustomPlan.encode(starterMeals(SeedFoods.INITIAL_FOODS)))
                }
                Scaffold(topBar = {
                    TopAppBar(
                        title = { Text("Calorie calculator", style = MaterialTheme.typography.titleLarge) },
                        navigationIcon = {
                            IconButton(onClick = ::finish) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            TextButton(onClick = { draft = CustomPlan.encode(starterMeals(foods)) }) {
                                Text("Reset")
                            }
                        }
                    )
                }) { padding ->
                    Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
                        ScreenList {
                            item { Hint("Add what you ate or plan to eat. Nothing here is saved to your plan.") }
                            mealBuilder(
                                meals = CustomPlan.decode(draft),
                                foods = foods,
                                onChange = { draft = CustomPlan.encode(it) },
                                showMealDetails = false
                            )
                        }
                    }
                }
            }
        }
    }
}
