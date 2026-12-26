package com.anshul.dietplan

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.work.ExistingWorkPolicy
import com.anshul.dietplan.notifications.PanchangAlerts
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.anshul.dietplan.ui.theme.DietTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anshul.dietplan.ui.DietPlannerApp
import com.anshul.dietplan.ui.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as DietApplication

        lifecycleScope.launch {
            if (app.preferencesRepository.userStateFlow.first().alertsEnabled) {
                PanchangAlerts.schedule(app, ExistingWorkPolicy.KEEP)
            }
        }

        setContent {
            DietTheme {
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