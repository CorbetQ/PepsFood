package fr.pepsfood.app

import androidx.compose.material3.*
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun allergenPicker(title: String, initial: List<String> = emptyList()): List<String> {
    val options =
        listOf(
            "gluten",
            "crustacés",
            "œufs",
            "poissons",
            "arachides",
            "soja",
            "lait",
            "fruits à coque",
            "céleri",
            "moutarde",
            "sésame",
            "sulfites",
            "lupin",
            "mollusques",
        )
    var selected by remember(initial) { mutableStateOf(initial) }
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = !open }) { Text(title + " · " + selected.size) }
    if (open)
        options.forEach { item ->
            FilterChip(
                item in selected,
                { selected = if (item in selected) selected - item else selected + item },
                label = { Text(item) },
            )
        }
    return selected
}

@Composable
internal fun ProductFacts(book: JSONObject, submit: (() -> JSONObject) -> Unit) {
    val products = book.getJSONArray("products").objects()
    if (products.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = !open }) { Text("Étiquette et seuil d’un produit") }
    if (!open) return
    val product = products[choose("Produit du catalogue", products.map { it.getString("name") })]
    key(product.toString()) {
        val facts = product.optJSONObject("facts")
        val declared = facts?.optJSONArray("allergens")
        var reviewed by remember { mutableStateOf(declared != null) }
        val selected =
            allergenPicker(
                "Allergènes et traces mentionnés",
                if (declared == null) emptyList()
                else (0 until declared.length()).map { declared.getString(it) },
            )
        FilterChip(
            reviewed,
            { reviewed = !reviewed },
            label = { Text("Étiquette et traces relues") },
        )
        val energy =
            field(
                "Énergie pour 100 g ou 100 ml (kcal)",
                if (facts == null || facts.isNull("kcalPer100")) ""
                else facts.getString("kcalPer100"),
            )
        val units = listOf(facts?.optString("basis") ?: "g", "g", "ml").distinct()
        val basis = units[choose("Base indiquée", units)]
        Button({
            submit {
                obj(
                    "type" to "label",
                    "product" to product.getString("id"),
                    "facts" to
                        obj(
                            "allergens" to if (reviewed) JSONArray(selected) else null,
                            "kcalPer100" to
                                energy.value
                                    .takeIf { it.isNotBlank() }
                                    ?.replace(',', '.')
                                    ?.toDouble(),
                            "basis" to basis,
                        ),
                )
            }
        }) {
            Text("Enregistrer l’étiquette")
        }
        val low = field("Seuil de réapprovisionnement", "0")
        val base = listOf("pièce", "g", "ml")
        val thresholdUnit = base[choose("Unité du seuil", base)]
        OutlinedButton({
            submit {
                obj(
                    "type" to "threshold",
                    "product" to product.getString("id"),
                    "unit" to thresholdUnit,
                    "quantity" to exact(low.value, 3),
                )
            }
        }) {
            Text("Appliquer le seuil")
        }
    }
}
