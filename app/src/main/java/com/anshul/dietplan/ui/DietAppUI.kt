package com.anshul.dietplan.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.anshul.dietplan.ui.dashboard.MealCard
import com.anshul.dietplan.ui.panchang.MorningAlertSwitch
import com.anshul.dietplan.ui.dashboard.MacroSummaryCard
import com.anshul.dietplan.domain.usecase.TrackedDay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.saveable.rememberSaveable
import com.anshul.dietplan.ui.about.AboutScreen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.data.repository.ActivityLevel
import com.anshul.dietplan.data.repository.FitnessGoal
import com.anshul.dietplan.domain.usecase.BaseDietType
import com.anshul.dietplan.domain.usecase.DailyDietPlan
import com.anshul.dietplan.domain.usecase.ResolvedDayDiet
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DietPlannerApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var about by rememberSaveable { mutableStateOf(false) }
    if (about) {
        AboutScreen(onBack = { about = false })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Panchang Diet Planner", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { about = true }) {
                        Icon(Icons.Default.Info, contentDescription = "About & updates")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = null) },
                    label = { Text("Daily Plan") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = { Text("Panchang Rules") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("Body & Goals") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.WaterDrop, contentDescription = null) },
                    label = { Text("Wellness") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> DailyPlanScreen(
                    state = state,
                    onPrevDay = { viewModel.shiftDate(-1) },
                    onNextDay = { viewModel.shiftDate(1) },
                    onToday = { viewModel.selectDate(LocalDate.now()) },
                    onCheck = viewModel::checkMeal,
                    onSwap = viewModel::swapFood
                )
                1 -> PanchangRulesScreen(
                    state = state,
                    onAlerts = viewModel::setAlerts,
                    onToggleWeekday = viewModel::toggleWeekdayRestriction,
                    onUpdateRules = viewModel::updateRules
                )
                2 -> ProfileScreen(
                    state = state,
                    onSave = viewModel::saveProfile
                )
                3 -> WellnessScreen(
                    state = state,
                    onAddWater = viewModel::addWater,
                    onSetWaterGoal = viewModel::setWaterGoal,
                    onSaveName = viewModel::saveProfileName,
                    onUpdateFoodPreferences = viewModel::updateFoodPreferences,
                    onSetManualLocation = viewModel::setManualLocation,
                    onSetDeviceLocation = viewModel::setDeviceLocation
                )
            }
        }
    }
}

@Composable
fun DailyPlanScreen(
    state: DietUiState,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onToday: () -> Unit,
    onCheck: (TrackedDay, Int, Boolean) -> Unit,
    onSwap: (TrackedDay, Int, Int, String) -> Unit
) {
    val day = state.day ?: return
    val plan = day.plan
    val formatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevDay) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Day")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.selectedDate.format(formatter),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (state.selectedDate != LocalDate.now()) {
                            TextButton(onClick = onToday, contentPadding = PaddingValues(0.dp)) {
                                Text("Jump to Today", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    IconButton(onClick = onNextDay) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Day")
                    }
                }
            }
        }

        item { PanchangStatusBanner(plan) }
        item {
            Text(
                "${state.profile.locationName} · " +
                    if (state.panchangIsOnline) "Online Panchang · cached locally" else "Offline Panchang estimate",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item { MacroSummaryCard(day) }

        itemsIndexed(plan.meals) { slot, _ ->
            MealCard(day, slot, onCheck, onSwap)
        }
    }
}

@Composable
fun PanchangStatusBanner(plan: DailyDietPlan) {
    val (badgeLabel, containerColor) = when (plan.resolvedDiet) {
        ResolvedDayDiet.NON_VEG_ALLOWED -> "NON-VEG ALLOWED" to Color(0xFFFFEBEE)
        ResolvedDayDiet.EGGS_ONLY -> "EGGETARIAN DAY" to Color(0xFFFFF8E1)
        ResolvedDayDiet.PURE_VEG -> "PURE VEG DAY" to Color(0xFFE8F5E9)
        ResolvedDayDiet.FALAHARI_VRAT -> "FALAHARI VRAT" to Color(0xFFF3E5F5)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = plan.panchang.tithiName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                AssistChip(
                    onClick = {},
                    label = { Text(badgeLabel, fontWeight = FontWeight.Bold, color = Color.Black) }
                )
            }
            if (plan.festivalName != null) {
                Text(
                    text = "Festival / Parva: ${plan.festivalName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFBF360C)
                )
            }
            Text(
                text = plan.statusReason,
                style = MaterialTheme.typography.bodySmall,
                color = Color.DarkGray
            )
            val astronomicalDetails = listOfNotNull(
                plan.panchang.nakshatraName?.let { "Nakshatra: $it" },
                plan.panchang.yogaName?.let { "Yoga: $it" },
                plan.panchang.karanaName?.let { "Karana: $it" }
            )
            if (astronomicalDetails.isNotEmpty()) {
                Text(
                    astronomicalDetails.joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.DarkGray
                )
            }
            plan.panchang.sunriseLocalTime?.let {
                Text("Local sunrise: $it", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PanchangRulesScreen(
    state: DietUiState,
    onAlerts: (Boolean) -> Unit,
    onToggleWeekday: (DayOfWeek) -> Unit,
    onUpdateRules: (
        BaseDietType, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean
    ) -> Unit
) {
    val profile = state.profile

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Base Dietary Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BaseDietType.entries.forEach { type ->
                    FilterChip(
                        selected = profile.baseDietType == type,
                        onClick = {
                            onUpdateRules(
                                type,
                                profile.vegOnEkadashi,
                                profile.falahariOnEkadashi,
                                profile.vegOnPradosh,
                                profile.vegOnPurnima,
                                profile.vegOnAmavasya,
                                profile.vegOnFestivals
                            )
                        },
                        label = {
                            Text(
                                when (type) {
                                    BaseDietType.PURE_VEG -> "Pure Veg"
                                    BaseDietType.EGGETARIAN -> "Eggetarian"
                                    BaseDietType.NON_VEG -> "All Non-Veg"
                                    BaseDietType.PANCHANG_FLEX -> "Non-Veg + Panchang Rules"
                                }
                            )
                        }
                    )
                }
            }
        }

        if (profile.baseDietType == BaseDietType.PANCHANG_FLEX || profile.baseDietType == BaseDietType.EGGETARIAN) {
            item { MorningAlertSwitch(profile.alertsEnabled, onAlerts) }
            item {
                Text("Weekly Pure-Veg Days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.values().forEach { day ->
                        FilterChip(
                            selected = day in profile.restrictedWeekdays,
                            onClick = { onToggleWeekday(day) },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) }
                        )
                    }
                }
            }

            item {
                Text("Tithi & Religious Observances", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                RuleSwitch("Pure Veg on Ekadashi (11th Tithi)", profile.vegOnEkadashi) {
                    onUpdateRules(profile.baseDietType, it, profile.falahariOnEkadashi, profile.vegOnPradosh, profile.vegOnPurnima, profile.vegOnAmavasya, profile.vegOnFestivals)
                }
                RuleSwitch("Falahari Vrat Menu on Ekadashi", profile.falahariOnEkadashi) {
                    onUpdateRules(profile.baseDietType, profile.vegOnEkadashi, it, profile.vegOnPradosh, profile.vegOnPurnima, profile.vegOnAmavasya, profile.vegOnFestivals)
                }
                RuleSwitch("Pure Veg on Pradosh Vrat (13th Tithi)", profile.vegOnPradosh) {
                    onUpdateRules(profile.baseDietType, profile.vegOnEkadashi, profile.falahariOnEkadashi, it, profile.vegOnPurnima, profile.vegOnAmavasya, profile.vegOnFestivals)
                }
                RuleSwitch("Pure Veg on Purnima", profile.vegOnPurnima) {
                    onUpdateRules(profile.baseDietType, profile.vegOnEkadashi, profile.falahariOnEkadashi, profile.vegOnPradosh, it, profile.vegOnAmavasya, profile.vegOnFestivals)
                }
                RuleSwitch("Pure Veg on Amavasya", profile.vegOnAmavasya) {
                    onUpdateRules(profile.baseDietType, profile.vegOnEkadashi, profile.falahariOnEkadashi, profile.vegOnPradosh, profile.vegOnPurnima, it, profile.vegOnFestivals)
                }
                RuleSwitch("Pure Veg on Hindu Festivals (Navratri, Shivaratri, etc.)", profile.vegOnFestivals) {
                    onUpdateRules(profile.baseDietType, profile.vegOnEkadashi, profile.falahariOnEkadashi, profile.vegOnPradosh, profile.vegOnPurnima, profile.vegOnAmavasya, it)
                }
            }
        }

        item {
            Text("Next 14 Days Panchang Schedule", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(state.upcomingDays) { day ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${day.date.format(DateTimeFormatter.ofPattern("EEE, dd MMM"))} • ${day.tithiName}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            day.festivalName ?: day.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = when (day.resolvedDiet) {
                            ResolvedDayDiet.NON_VEG_ALLOWED -> "Non-Veg"
                            ResolvedDayDiet.EGGS_ONLY -> "Eggs"
                            ResolvedDayDiet.PURE_VEG -> "Veg"
                            ResolvedDayDiet.FALAHARI_VRAT -> "Vrat"
                        },
                        fontWeight = FontWeight.Bold,
                        color = if (day.resolvedDiet == ResolvedDayDiet.NON_VEG_ALLOWED) Color(0xFFC62828) else Color(0xFF2E7D32)
                    )
                }
            }
        }
    }
}

@Composable
fun RuleSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    state: DietUiState,
    onSave: (Int, Int, Int, ActivityLevel, FitnessGoal, Boolean) -> Unit
) {
    val p = state.profile
    var heightText by remember(p.heightCm) { mutableStateOf(p.heightCm.toString()) }
    var weightText by remember(p.weightKg) { mutableStateOf(p.weightKg.toString()) }
    var ageText by remember(p.age) { mutableStateOf(p.age.toString()) }
    var activity by remember(p.activityLevel) { mutableStateOf(p.activityLevel) }
    var goal by remember(p.goal) { mutableStateOf(p.goal) }
    var supplements by remember(p.includeSupplements) { mutableStateOf(p.includeSupplements) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Biometrics & Fitness Goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it.filter(Char::isDigit) },
                label = { Text("Height (cm) — 180 cm = 5'11\"") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it.filter(Char::isDigit) },
                label = { Text("Current Weight (kg)") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = ageText,
                onValueChange = { ageText = it.filter(Char::isDigit) },
                label = { Text("Age (years)") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Text("Goal", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FitnessGoal.entries.forEach { g ->
                    FilterChip(
                        selected = goal == g,
                        onClick = { goal = g },
                        label = { Text(g.label) }
                    )
                }
            }
        }
        item {
            Text("Training Frequency", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActivityLevel.entries.forEach { a ->
                    FilterChip(
                        selected = activity == a,
                        onClick = { activity = a },
                        label = { Text(a.label) }
                    )
                }
            }
        }
        item {
            RuleSwitch("Include Whey Protein & Creatine Monohydrate (Veg)", supplements) {
                supplements = it
            }
        }
        item {
            Button(
                onClick = {
                    onSave(
                        heightText.toIntOrNull() ?: p.heightCm,
                        weightText.toIntOrNull() ?: p.weightKg,
                        ageText.toIntOrNull() ?: p.age,
                        activity,
                        goal,
                        supplements
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Recalculate Diet Plan")
            }
        }
    }
}