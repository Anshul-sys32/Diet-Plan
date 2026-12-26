package com.anshul.dietplan.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.domain.usecase.formatGrams
import com.anshul.dietplan.ui.DietUiState
import com.anshul.dietplan.ui.Hint
import com.anshul.dietplan.ui.ScreenList
import com.anshul.dietplan.ui.SectionCard
import com.anshul.dietplan.ui.shareText
import com.anshul.dietplan.ui.theme.style
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun CalendarScreen(state: DietUiState, onOpenDay: (LocalDate) -> Unit) {
    var showList by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    ScreenList {
        item {
            SectionCard(title = "Grocery list", subtitle = "Totals for the next 7 days, as served (cooked) weights.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { showList = !showList }) {
                        Icon(Icons.Outlined.ShoppingCart, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (showList) "Hide list" else "Show ${state.grocery.size} items")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        shareText(context, "Grocery list", state.grocery.joinToString("\n") {
                            "• ${it.name}: ${formatGrams(it.grams)}"
                        })
                    }) { Icon(Icons.Outlined.Share, "Share grocery list") }
                }
                if (showList) {
                    state.grocery.forEach {
                        Row {
                            Text(it.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(formatGrams(it.grams), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        item {
            Text("Next 14 days", style = MaterialTheme.typography.titleLarge)
            Hint("Tap a day to see its meals.")
        }
        items(state.upcomingDays, key = { it.date.toString() }) { day ->
            val style = day.resolvedDiet.style()
            SectionCard(Modifier.clickable { onOpenDay(day.date) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${day.date.dayOfMonth}", style = MaterialTheme.typography.titleLarge)
                        Hint(day.date.format(DateTimeFormatter.ofPattern("EEE")))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(day.tithiName, style = MaterialTheme.typography.titleSmall)
                        Hint(day.festivalName ?: day.reason)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        style.short,
                        Modifier
                            .background(style.start, MaterialTheme.shapes.small)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
