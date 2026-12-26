package com.anshul.dietplan.ui.custom

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.data.local.FoodItemEntity
import com.anshul.dietplan.ui.DietUiState
import com.anshul.dietplan.ui.MainViewModel
import com.anshul.dietplan.domain.usecase.portion
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private data class FoodDraft(val name:String, val grams:String="100")
private data class MealDraft(val title:String, val time:String, val items:List<FoodDraft>)
private data class Micro(val fibre:Double=0.0,val calcium:Double=0.0,val iron:Double=0.0,val potassium:Double=0.0,val sodium:Double=0.0,val vitaminC:Double=0.0,val known:Boolean=false) {
    operator fun plus(o:Micro)=Micro(fibre+o.fibre,calcium+o.calcium,iron+o.iron,potassium+o.potassium,sodium+o.sodium,vitaminC+o.vitaminC,known||o.known)
}
// Approximate generic edible-food values per 100 g; foods without a profile are excluded from micronutrient totals.
private val micros=mapOf(
"Ripe Banana" to Micro(2.6,5.0,.26,358.0,1.0,8.7,true),
"Rolled Oats" to Micro(10.1,52.0,4.25,362.0,6.0,0.0,true),
"Almonds" to Micro(12.5,269.0,3.71,733.0,1.0,0.0,true),
"Walnuts" to Micro(6.7,98.0,2.91,441.0,2.0,0.0,true),
"Cashews" to Micro(3.3,37.0,6.68,660.0,12.0,0.0,true),
"Chia Seeds" to Micro(34.4,631.0,7.72,407.0,16.0,1.6,true),
"Flax Seeds" to Micro(27.3,255.0,5.73,813.0,30.0,0.6,true),
"Pumpkin Seeds" to Micro(6.0,46.0,8.82,809.0,7.0,1.9,true),
"Sunflower Seeds" to Micro(8.6,78.0,5.25,645.0,9.0,1.4,true),
"Sesame Seeds" to Micro(11.8,975.0,14.55,468.0,11.0,0.0,true),
"Cooked Basmati / Steamed Rice" to Micro(.4,10.0,.2,35.0,1.0,0.0,true),
"Fresh Curd (Dahi)" to Micro(0.0,121.0,.05,155.0,46.0,0.0,true),
"Paneer (Cottage Cheese)" to Micro(0.0,208.0,.2,138.0,18.0,0.0,true),
"Boiled Whole Eggs" to Micro(0.0,50.0,1.19,126.0,124.0,0.0,true),
"Chicken Breast (Cooked)" to Micro(0.0,15.0,1.04,256.0,74.0,0.0,true),
"Toned / Full-Cream Milk" to Micro(0.0,120.0,.03,150.0,43.0,0.0,true),
"Raisins" to Micro(3.7,50.0,1.88,749.0,11.0,2.3,true),
"Dates" to Micro(6.7,39.0,1.02,656.0,2.0,0.0,true)
)
private fun decode(raw:String, foods:List<FoodItemEntity>):List<MealDraft> = runCatching {
 val a=JSONArray(raw); List(a.length()){i->val m=a.getJSONObject(i);val rows=m.getJSONArray("items");MealDraft(m.optString("title","Meal ${i+1}"),m.optString("time",""),List(rows.length()){j->val r=rows.getJSONObject(j);FoodDraft(r.optString("food",foods.firstOrNull()?.name.orEmpty()),r.optInt("grams",100).toString())})}
}.getOrDefault(emptyList()).ifEmpty{listOf(MealDraft("Breakfast","8:00 AM",listOf(FoodDraft(foods.firstOrNull()?.name.orEmpty()))))}
private fun encode(meals:List<MealDraft>):String { val a=JSONArray();meals.forEach{m->val rows=JSONArray();m.items.forEach{rows.put(JSONObject().put("food",it.name).put("grams",it.grams.toIntOrNull()?.coerceIn(1,3000)?:100))};a.put(JSONObject().put("title",m.title).put("time",m.time).put("items",rows))};return a.toString() }
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomPlanScreen(state:DietUiState,viewModel:MainViewModel) {
 val foods=state.foods;val names=foods.map{it.name}
 var meals by remember(state.profile.customPlanJson,foods){mutableStateOf(decode(state.profile.customPlanJson,foods))}
 val valid=meals.flatMap{it.items}.mapNotNull{r->val g=r.grams.toIntOrNull()?.takeIf{it in 1..3000}?:return@mapNotNull null;foods.firstOrNull{it.name==r.name}?.let{it to g}}
 val kcal=valid.sumOf{it.first.portion(it.second).calories};val protein=valid.sumOf{it.first.portion(it.second).protein};val carbs=valid.sumOf{it.first.portion(it.second).carbs};val fat=valid.sumOf{it.first.portion(it.second).fats}
 var fibre=0.0;var calcium=0.0;var iron=0.0;var potassium=0.0;var sodium=0.0;var vitc=0.0;var known=0
 valid.forEach{(food,g)->val n=micros[food.name];if(n!=null){val f=g/100.0;fibre+=n.fibre*f;calcium+=n.calcium*f;iron+=n.iron*f;potassium+=n.potassium*f;sodium+=n.sodium*f;vitc+=n.vitaminC*f;known+=g}}
 val total=valid.sumOf{it.second};val isSaved=state.profile.customPlanJson==encode(meals)
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  item{Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text("Custom plan maker",style=MaterialTheme.typography.titleLarge);Text("Choose foods, enter gram weights and build reusable meals. This plan replaces the generated menu; Panchang restrictions will not change it.")}}}
  item{Card{Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){Text("Daily nutrition",style=MaterialTheme.typography.titleMedium);Text("$kcal kcal · Protein $protein g · Carbs $carbs g · Fat $fat g",style=MaterialTheme.typography.titleMedium);HorizontalDivider();Text("Micronutrients · estimated",style=MaterialTheme.typography.titleSmall);Text("Fibre ${"%.1f".format(Locale.US,fibre)} g · Calcium ${"%.0f".format(Locale.US,calcium)} mg");Text("Iron ${"%.1f".format(Locale.US,iron)} mg · Potassium ${"%.0f".format(Locale.US,potassium)} mg");Text("Sodium ${"%.0f".format(Locale.US,sodium)} mg · Vitamin C ${"%.1f".format(Locale.US,vitc)} mg");Text(if(known>=total)"Micronutrient estimates available for selected foods." else "${total-known} g has no micronutrient profile yet; unavailable values are not guessed.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
  items(meals.size){mi->val meal=meals[mi];Card{Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Text("Meal ${mi+1}",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f));IconButton(onClick={if(meals.size>1)meals=meals.filterIndexed{i,_->i!=mi}}){Icon(Icons.Outlined.Delete,"Delete meal")}}
   OutlinedTextField(meal.title,{v->meals=meals.toMutableList().also{it[mi]=meal.copy(title=v.take(50))}},label={Text("Meal name")},singleLine=true,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(meal.time,{v->meals=meals.toMutableList().also{it[mi]=meal.copy(time=v.take(30))}},label={Text("Time (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
   meal.items.forEachIndexed{ri,row->var expanded by remember(mi,ri){mutableStateOf(false)}
    Row(verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.weight(1f)){OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){Text(row.name,maxLines=1)};DropdownMenu(expanded,onDismissRequest={expanded=false}){names.forEach{name->DropdownMenuItem(text={Text(name)},onClick={meals=meals.toMutableList().also{list->val rows=list[mi].items.toMutableList();rows[ri]=row.copy(name=name);list[mi]=list[mi].copy(items=rows)};expanded=false})}}}
     Spacer(Modifier.width(6.dp))
     OutlinedTextField(row.grams,{v->meals=meals.toMutableList().also{list->val rows=list[mi].items.toMutableList();rows[ri]=row.copy(grams=v.filter(Char::isDigit).take(4));list[mi]=list[mi].copy(items=rows)}},label={Text("Grams")},suffix={Text("g")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,modifier=Modifier.width(112.dp))
     IconButton(onClick={meals=meals.toMutableList().also{list->val rows=list[mi].items.toMutableList();if(rows.size>1)rows.removeAt(ri);list[mi]=list[mi].copy(items=rows)}}){Icon(Icons.Outlined.Delete,"Remove food")}
    }
    val g=row.grams.toIntOrNull()?.takeIf{it in 1..3000};val f=foods.firstOrNull{it.name==row.name};if(g!=null&&f!=null){val x=f.portion(g);Text("${x.calories} kcal · P ${x.protein} g · C ${x.carbs} g · F ${x.fats} g",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
   }
   TextButton(onClick={val first=names.firstOrNull()?:return@TextButton;meals=meals.toMutableList().also{list->list[mi]=meal.copy(items=meal.items+FoodDraft(first))}}){Icon(Icons.Outlined.Add,null);Text("Add food")}
  }}}
  item{OutlinedButton(onClick={meals=meals+MealDraft("New meal","",listOf(FoodDraft(names.firstOrNull().orEmpty())))},modifier=Modifier.fillMaxWidth()){Icon(Icons.Outlined.Add,null);Text("Add custom meal")}}
  item{Button(onClick={viewModel.saveCustomPlan(encode(meals))},enabled=valid.isNotEmpty()&&!isSaved,modifier=Modifier.fillMaxWidth()){Text(if(isSaved)"Plan saved" else "Save custom plan")};Text("Nutrition values are estimates from generic food profiles. Brand, preparation and cooking method can change actual values.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
 }
}
