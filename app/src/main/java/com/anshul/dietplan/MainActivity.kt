package com.anshul.dietplan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anshul.dietplan.ui.DietPlannerApp
import com.anshul.dietplan.ui.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as DietApplication

        setContent {
            MaterialTheme {
                val vm: MainViewModel = viewModel(
                    factory = MainViewModel.Factory(
                        prefsRepo = app.preferencesRepository,
                        dietDao = app.database.dietDao()
                    )
                )
                DietPlannerApp(viewModel = vm)
            }
        }
    }
}