package com.anshul.dietplan.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anshul.dietplan.ui.about.AboutScreen
import com.anshul.dietplan.ui.calendar.CalendarScreen
import com.anshul.dietplan.ui.dashboard.TodayScreen
import com.anshul.dietplan.ui.panchang.RulesScreen
import com.anshul.dietplan.ui.profile.ProfileScreen
import com.anshul.dietplan.ui.custom.CustomPlanScreen

private enum class Tab(val label: String, val title: String, val icon: ImageVector) {
    TODAY("Today", "Diet Planner", Icons.Outlined.RestaurantMenu),
    CALENDAR("Calendar", "Calendar", Icons.Outlined.CalendarMonth),
    RULES("Rules", "Panchang rules", Icons.Outlined.Tune),
    PROFILE("Profile", "Profile & goals", Icons.Outlined.Person),
    CUSTOM("Build", "Custom plan", Icons.Outlined.EditNote)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DietPlannerApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var about by rememberSaveable { mutableStateOf(false) }
    // Keeps each tab's unsaved input and scroll position while another tab is shown.
    val tabStates = rememberSaveableStateHolder()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshToday()
        onPauseOrDispose { }
    }
    if (about) {
        AboutScreen(onBack = { about = false })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val name = state.profile.displayName
                    Text(
                        if (tab == Tab.TODAY && name.isNotBlank()) "Namaste, $name" else tab.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1
                    )
                },
                actions = {
                    IconButton(onClick = { about = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "About & updates")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            val day = state.day
            if (day == null) {
                CircularProgressIndicator()
            } else tabStates.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.TODAY -> TodayScreen(state, day, viewModel, onEditCustomPlan = { tab = Tab.CUSTOM })
                    Tab.CALENDAR -> CalendarScreen(state, onOpenDay = {
                        viewModel.selectDate(it)
                        tab = Tab.TODAY
                    })
                    Tab.RULES -> RulesScreen(state, viewModel)
                    Tab.PROFILE -> ProfileScreen(state, viewModel)
                    Tab.CUSTOM -> CustomPlanScreen(state, viewModel)
                }
            }
        }
    }
}
