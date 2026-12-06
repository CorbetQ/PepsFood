package fr.pepsfood.app

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun price(row: JSONObject, key: String, currency: String) =
    if (row.isNull(key)) "inconnu"
    else
        NumberFormat.getCurrencyInstance(Locale.FRANCE)
            .apply { this.currency = java.util.Currency.getInstance(currency) }
            .format(row.getLong(key) / 100.0)

@Composable
internal fun FoodInsights(
    book: JSONObject,
    mode: String,
    recipe: JSONObject? = null,
    submit: (() -> JSONObject) -> Unit = {},
) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val currency = book.optString("currency", "EUR")
    val domain = remember { LocalDomain(c) }
    val day = LocalDate.now(java.time.ZoneId.of(book.getString("zone")))
    var result by remember(book, recipe, mode) { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf("") }
    fun read(request: JSONObject) {
        scope.launch {
            try {
                result = domain.query(book, request)
                error = ""
            } catch (e: Exception) {
                error = e.message ?: "Lecture indisponible."
            }
        }
    }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    when (mode) {
        "match" -> {
            if (recipe == null) return
            OutlinedButton({
                read(
                    obj(
                        "type" to "match",
                        "day" to day.toString(),
                        "servings" to recipe.getInt("servings"),
                        "recipe" to recipe.getString("id"),
                    )
                )
            }) {
                Text("Vérifier les ingrédients")
            }
            result?.let { r ->
                Text("${r.getInt("covered")} / ${r.getInt("total")} ingrédients couverts")
                r.getJSONArray("ingredients")
                    .objects()
                    .filter { it.getLong("missing") > 0 }
                    .forEach { i ->
                        val p =
                            book.getJSONArray("products").objects().first {
                                it.getString("id") == i.getString("product")
                            }
                        Text(
                            p.getString("name") +
                                " · manque " +
                                quantity(i.getInt("missing")) +
                                " " +
                                i.getString("unit")
                        )
                    }
            }
        }
        "prices" -> {
            val list = field("Liste à comparer", "Courses")
            OutlinedButton({ read(obj("type" to "prices", "list" to list.value)) }) {
                Text("Comparer les magasins")
            }
            result?.let { r ->
                val stores = r.getJSONArray("stores").objects()
                if (stores.isEmpty()) Text("Aucun prix observé par magasin.")
                stores.forEach { s ->
                    Text(
                        s.getString("store") +
                            " · " +
                            s.getInt("covered") +
                            "/" +
                            s.getInt("total") +
                            " articles · sous-total " +
                            price(s, "subtotal", currency)
                    )
                    s.getJSONArray("rows").objects().forEach { i ->
                        Text(
                            i.getString("name") +
                                " · " +
                                price(i, "cents", currency) +
                                (if (i.isNull("date")) "" else " · " + i.getString("date"))
                        )
                    }
                }
            }
        }
        "preview" -> {
            val avoid = allergenPicker("Allergènes à éviter")
            if (avoid.isNotEmpty())
                Text(
                    "Les produits sans étiquette relue sont exclus. Vérifiez les emballages et les contaminations croisées."
                )
            val days = field("Dîners à proposer", "3")
            val minutes = field("Minutes disponibles", "30")
            val servings = field("Portions par dîner", "2")
            val budget = field("Budget cumulé ($currency), facultatif")
            OutlinedButton({
                runCatching {
                        val n = days.value.toInt()
                        require(n in 1..31)
                        val time = minutes.value.toInt()
                        val people = servings.value.toInt()
                        require(time in 1..1440 && people in 1..100)
                        read(
                            obj(
                                "type" to "preview",
                                "avoid" to JSONArray(avoid),
                                "days" to
                                    JSONArray(
                                        (0 until n).map { day.plusDays(it.toLong()).toString() }
                                    ),
                                "minutes" to time,
                                "servings" to people,
                                "budget" to
                                    budget.value.takeIf { it.isNotBlank() }?.let { exact(it, 2) },
                            )
                        )
                    }
                    .onFailure { error = "Vérifiez la durée, le budget et les portions." }
            }) {
                Text("Proposer un menu")
            }
            result?.let { r ->
                val entries = r.getJSONArray("entries").objects()
                if (entries.isEmpty()) Text("Aucune proposition pour ces contraintes.")
                entries.forEach { e ->
                    val name =
                        book
                            .getJSONArray("recipes")
                            .objects()
                            .first { it.getString("id") == e.getString("recipe") }
                            .getString("name")
                    OutlinedButton({
                        submit {
                            obj(
                                "type" to "plan",
                                "entry" to
                                    obj(
                                        "day" to e.getString("day"),
                                        "recipe" to e.getString("recipe"),
                                        "slot" to "soir",
                                        "servings" to e.getInt("servings"),
                                    ),
                            )
                        }
                    }) {
                        Text("Planifier " + name + " · " + e.getString("day"))
                    }
                }
            }
        }
        "report" -> {
            val period = field("Période du bilan (AAAA ou AAAA-MM)", day.toString().take(7))
            OutlinedButton(
                { read(obj("type" to "report", "period" to period.value)) },
                enabled = period.value.matches(Regex("""\d{4}(-(0[1-9]|1[0-2]))?""")),
            ) {
                Text("Calculer mon bilan")
            }
            result?.let { r ->
                Text(
                    "Achats confirmés · " +
                        price(r, "confirmedKnownCents", currency) +
                        " renseignés · " +
                        r.getInt("unknownPurchasePrices") +
                        " prix inconnu(s)"
                )
                Text("Repas maison · " + r.getInt("cooked"))
                Text(
                    "Pertes estimées · " +
                        price(r, "wasteKnownCents", currency) +
                        " renseignés · " +
                        r.getInt("unknownWasteCosts") +
                        " coût(s) inconnu(s)"
                )
            }
        }
    }
}
