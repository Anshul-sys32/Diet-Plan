package com.anshul.dietplan.ui.custom

internal data class Micro(val fibre:Double=0.0,val calcium:Double=0.0,val iron:Double=0.0,val potassium:Double=0.0,val sodium:Double=0.0,val vitaminC:Double=0.0,val known:Boolean=false) {
    operator fun plus(o:Micro)=Micro(fibre+o.fibre,calcium+o.calcium,iron+o.iron,potassium+o.potassium,sodium+o.sodium,vitaminC+o.vitaminC,known||o.known)
}
// Approximate generic edible-food values per 100 g; foods without a profile are excluded from micronutrient totals.
internal val micros=mapOf(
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
