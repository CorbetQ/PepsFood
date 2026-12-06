package fr.pepsfood.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun selection(
    label: String,
    values: List<String>,
    value: String,
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }) { Text("$label · $value") }
        DropdownMenu(open, { open = false }) {
            values.forEach { option ->
                DropdownMenuItem(
                    { Text(option) },
                    {
                        onSelect(option)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
internal fun rememberSearch(book: JSONObject, text: String): JSONObject? {
    val context = LocalContext.current
    val domain = remember { LocalDomain(context) }
    var response by remember(book, text) { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(book, text) {
        if (text.isNotBlank()) delay(180)
        try {
            response = domain.query(book, obj("type" to "localSearch", "text" to text.trim()))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            response =
                obj(
                    "category" to "Autre",
                    "matches" to JSONArray(),
                    "categories" to JSONArray(listOf("Autre")),
                )
        }
    }
    return response
}

@Composable
internal fun RecipeAssistant(book: JSONObject, day: LocalDate, submit: (() -> JSONObject) -> Unit) {
    val context = LocalContext.current
    val domain = remember { LocalDomain(context) }
    val scope = rememberCoroutineScope()
    var draft by remember(book) { mutableStateOf<JSONObject?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    if (book.getJSONArray("products").length() == 0) {
        Text("Ajoutez un produit dans Stocks pour obtenir une proposition.")
        return
    }
    Text("Cuisiner mon stock", style = MaterialTheme.typography.titleLarge)
    val wish = field("Envie ou plat (facultatif)")
    var withExtras by remember { mutableStateOf(false) }
    var place by remember { mutableStateOf("") }
    var additions by remember(book) { mutableStateOf(JSONArray()) }
    var portions by remember { mutableStateOf("2") }
    selection("Portions", (1..8).map { it.toString() }, portions) {
        portions = it
        draft = null
    }
    Row(
        modifier =
            androidx.compose.ui.Modifier.toggleable(
                value = withExtras,
                enabled = !busy,
                role = androidx.compose.ui.semantics.Role.Checkbox,
                onValueChange = {
                    withExtras = it
                    draft = null
                },
            ),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Checkbox(checked = withExtras, onCheckedChange = null)
        Text("Proposer des ingrédients à acheter")
    }
    if (withExtras) {
        OutlinedTextField(
            value = place,
            onValueChange = {
                place = it
                draft = null
            },
            enabled = !busy,
            singleLine = true,
            label = { Text("Ville ou code postal pour les prix") },
        )
    }
    Button(
        {
            scope.launch {
                busy = true
                try {
                    val proposal =
                        domain.query(
                            book,
                            obj(
                                    "type" to "localRecipe",
                                    "text" to wish.value,
                                    "servings" to portions.toInt(),
                                    "day" to day.toString(),
                                )
                                .apply { if (withExtras) put("place", place.trim()) },
                        )
                    additions = proposal.optJSONArray("additions") ?: JSONArray()
                    draft = proposal.optJSONObject("recipe")
                    message =
                        if (draft == null)
                            proposal.optString(
                                "reason",
                                "Aucune idée compatible avec le stock utilisable. Vous pouvez écrire votre recette.",
                            )
                        else ""
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = "Suggestion indisponible sur cet appareil."
                } finally {
                    busy = false
                }
            }
        },
        enabled = !busy,
    ) {
        Text(if (busy) "Préparation…" else "Proposer une recette")
    }
    Text("Suggestion calculée sur cet appareil.", style = MaterialTheme.typography.bodySmall)
    if (message.isNotEmpty()) Text(message)
    draft?.let { recipe ->
        key(recipe) {
            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FoodArt(recipeArt(recipe.getString("name")), Modifier.size(60.dp))
                Text("Brouillon", style = MaterialTheme.typography.titleMedium)
            }
            if (additions.length() > 0) {
                Text("Achats facultatifs · au choix", style = MaterialTheme.typography.titleMedium)
                additions.objects().forEach { item ->
                    Text(item.getString("name") + " · " + item.getInt("grams") + " g")
                    Text(item.getString("price"), style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Source : Open Prices / Open Food Facts · ODbL 1.0. Estimation pour la quantité utilisée.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val title = field("Nom de la recette", recipe.getString("name"))
            val duration = field("Durée en minutes", recipe.getInt("minutes").toString())
            val products =
                book.getJSONArray("products").objects().associateBy { it.getString("id") }
            val quantities =
                recipe.getJSONArray("ingredients").objects().map { ingredient ->
                    val p = products.getValue(ingredient.getString("product"))
                    ingredient to
                        field(
                            p.getString("name") + " (" + ingredient.getString("unit") + ")",
                            quantity(ingredient.getInt("quantity")),
                        )
                }
            val steps =
                field(
                    "Étapes, une par ligne",
                    recipe.getJSONArray("steps").let { a ->
                        (0 until a.length()).joinToString("\n") { a.getString(it) }
                    },
                )
            Button(
                {
                    submit {
                        val result =
                            JSONObject(recipe.toString())
                                .put("name", title.value.trim())
                                .put("minutes", duration.value.toInt())
                                .put(
                                    "steps",
                                    JSONArray(
                                        steps.value
                                            .lines()
                                            .map { it.trim() }
                                            .filter { it.isNotBlank() }
                                    ),
                                )
                        result.put(
                            "ingredients",
                            JSONArray(
                                quantities.map { (i, q) ->
                                    JSONObject(i.toString()).put("quantity", exact(q.value, 3))
                                }
                            ),
                        )
                        obj("type" to "recipe", "recipe" to result)
                    }
                },
                enabled =
                    title.value.isNotBlank() &&
                        steps.value.isNotBlank() &&
                        duration.value.toIntOrNull() in 1..1440 &&
                        quantities.all { (_, q) ->
                            runCatching { exact(q.value, 3) > 0 }.getOrDefault(false)
                        },
            ) {
                Text("Enregistrer la recette")
            }
            TextButton({
                draft = null
                message = ""
            }) {
                Text("Annuler le brouillon")
            }
        }
    }
}

@Composable
internal fun inventoryCategories(book: JSONObject): JSONObject {
    val context = LocalContext.current
    val domain = remember { LocalDomain(context) }
    var categories by remember(book) { mutableStateOf(JSONObject()) }
    LaunchedEffect(book) {
        try {
            categories = domain.query(book, obj("type" to "inventoryCategories"))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            categories = JSONObject()
        }
    }
    return categories
}
