package fr.pepsfood.app

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private fun JSONArray.strings() = (0 until length()).map { getString(it) }

@Composable
internal fun RecipeCatalog(
    account: String,
    household: String,
    store: FoodStore,
    courses: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    KitchenTile("Catalogue de recettes", "Chercher par ingrédient ou par catégorie") { open = true }
    if (!open) return
    if (account == "local") {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Catalogue de recettes") },
            text = {
                Text(
                    "Connectez-vous à votre foyer PepsID pour consulter les recettes du serveur. Votre carnet reste disponible sur cet appareil."
                )
            },
            confirmButton = { TextButton({ open = false }) { Text("Revenir à mes recettes") } },
        )
        return
    }
    key(account, household) {
        CatalogDialog(
            read = { suffix -> store.catalog(account, suffix) },
            writable = {
                store.households(account).any {
                    it.optString("id") == household &&
                        it.optString("role") != "lecture" &&
                        it.optBoolean("accepted")
                }
            },
            add = { items -> store.stageShopping(account, household, items) },
            close = { open = false },
            courses = {
                open = false
                courses()
            },
        )
    }
}

@Composable
internal fun CatalogDialog(
    read: suspend (String) -> JSONObject,
    writable: suspend () -> Boolean,
    add: suspend (List<JSONObject>) -> Unit,
    close: () -> Unit,
    courses: () -> Unit,
) {
    val context = LocalContext.current
    val domain = remember { LocalDomain(context) }
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectCategory by remember { mutableStateOf(false) }
    var canShop by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    var next by remember { mutableStateOf<Int?>(null) }
    var rows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var id by remember { mutableStateOf<String?>(null) }
    var recipe by remember { mutableStateOf<JSONObject?>(null) }
    var ingredients by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    val selected = remember { mutableStateListOf<Int>() }
    val added = remember { mutableStateListOf<Int>() }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    fun back() {
        if (id == null) close() else id = null
    }
    LaunchedEffect(query, category, offset, id, retry) {
        loading = true
        error = ""
        feedback = ""
        try {
            val current = id
            if (current == null) {
                if (categories.isEmpty()) {
                    canShop = writable()
                    categories =
                        read("/categories")
                            .getJSONArray("items")
                            .objects()
                            .map { it.getString("category") }
                            .sorted()
                }
                val params =
                    Uri.Builder()
                        .appendQueryParameter("limit", "10")
                        .appendQueryParameter("offset", offset.toString())
                if (query.isNotBlank()) params.appendQueryParameter("q", query)
                if (category.isNotBlank()) params.appendQueryParameter("category", category)
                val page = read(params.build().toString())
                rows = page.getJSONArray("items").objects()
                next = if (page.isNull("nextOffset")) null else page.getInt("nextOffset")
            } else {
                recipe = read("/" + Uri.encode(current))
                ingredients =
                    domain
                        .query(
                            JSONObject(),
                            obj(
                                "type" to "catalogIngredients",
                                "lines" to recipe!!.getJSONArray("ingredients"),
                            ),
                        )
                        .getJSONArray("rows")
                        .objects()
                selected.clear()
                selected.addAll(ingredients.indices)
                added.clear()
            }
            listState.scrollToItem(0)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "Le catalogue est indisponible. Vérifiez votre connexion."
        } finally {
            loading = false
        }
    }
    Dialog(
        onDismissRequest = { if (!saving) back() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton({ back() }, enabled = !saving) {
                    Text(if (id == null) "Fermer le catalogue" else "Retour aux résultats")
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (id == null) {
                        item {
                            Text(
                                "Catalogue de recettes",
                                Modifier.semantics { heading() },
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        }
                        item {
                            OutlinedTextField(
                                typed,
                                { typed = it.take(120) },
                                label = { Text("Nom ou ingrédient") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        item {
                            OutlinedButton(
                                { selectCategory = true },
                                enabled = categories.isNotEmpty(),
                            ) {
                                Text("Catégorie · " + category.ifEmpty { "Toutes les catégories" })
                            }
                        }
                        item {
                            Button({
                                offset = 0
                                query = typed.trim()
                                retry++
                            }) {
                                Text("Rechercher")
                            }
                        }
                    }
                    if (loading) item { Text("Chargement des recettes…") }
                    else if (error.isNotEmpty())
                        item {
                            Text(error)
                            Button({ retry++ }) { Text("Réessayer") }
                        }
                    else if (id == null) {
                        item {
                            Text(
                                if (rows.isEmpty())
                                    "Aucune recette trouvée. Essayez un autre mot ou une autre catégorie."
                                else "Recettes ${offset+1} à ${offset+rows.size}"
                            )
                        }
                        items(rows) { r ->
                            KitchenTile(
                                r.getString("title"),
                                listOfNotNull(
                                        r.getJSONArray("categories").strings().firstOrNull(),
                                        if (r.isNull("minutes")) null
                                        else "${r.getInt("minutes")} min",
                                    )
                                    .joinToString(" · "),
                                recipeArt(
                                    r.getString("title"),
                                    r.getJSONArray("categories").strings().joinToString(" "),
                                ),
                            ) {
                                recipe = null
                                id = r.getString("id")
                            }
                        }
                        if (offset > 0)
                            item {
                                OutlinedButton({ offset = (offset - 10).coerceAtLeast(0) }) {
                                    Text("Page précédente")
                                }
                            }
                        next?.let { n ->
                            item { OutlinedButton({ offset = n }) { Text("Page suivante") } }
                        }
                    } else
                        recipe?.let { r ->
                            item {
                                Text(
                                    r.getString("title"),
                                    Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.headlineMedium,
                                )
                                FoodArt(
                                    recipeArt(
                                        r.getString("title"),
                                        r.getJSONArray("categories").strings().joinToString(" "),
                                    ),
                                    Modifier.size(104.dp),
                                )
                                Text(
                                    (r.getJSONArray("categories").strings() +
                                            listOfNotNull(
                                                if (r.isNull("servings")) null
                                                else "${r.getInt("servings")} portions",
                                                if (r.isNull("minutes")) null
                                                else "${r.getInt("minutes")} min",
                                            ))
                                        .joinToString(" · ")
                                )
                            }
                            item {
                                Text("Ingrédients", style = MaterialTheme.typography.titleLarge)
                                Text("Décochez ce que vous avez déjà.")
                            }
                            item {
                                TextButton(
                                    {
                                        if (selected.isEmpty())
                                            selected.addAll(
                                                ingredients.indices.filter { it !in added }
                                            )
                                        else selected.clear()
                                    },
                                    enabled = !saving && added.size < ingredients.size,
                                ) {
                                    Text(
                                        if (selected.isEmpty()) "Tout sélectionner"
                                        else "Tout désélectionner"
                                    )
                                }
                            }
                            items(ingredients.size) { i ->
                                val section = ingredients[i].optString("section")
                                if (
                                    section.isNotBlank() &&
                                        section !=
                                            ingredients.getOrNull(i - 1)?.optString("section")
                                )
                                    Text(section, style = MaterialTheme.typography.titleSmall)
                                Row(
                                    Modifier.fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .toggleable(
                                            i in selected,
                                            enabled = !saving && i !in added,
                                            role = Role.Checkbox,
                                            onValueChange = {
                                                if (it) selected.add(i) else selected.remove(i)
                                            },
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(i in selected, null)
                                    Text(
                                        ingredients[i].getString("raw"),
                                        Modifier.padding(start = 8.dp),
                                    )
                                }
                            }
                            item {
                                Text("Préparation", style = MaterialTheme.typography.titleLarge)
                            }
                            items(r.getJSONArray("steps").strings()) { step -> Text(step) }
                            item {
                                Text(
                                    listOfNotNull(
                                            r.optString("author").takeUnless {
                                                it.isBlank() || it == "null"
                                            },
                                            r.getString("source"),
                                            r.getString("license"),
                                            r.getString("url"),
                                        )
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                }
                if (id != null && !loading && error.isEmpty() && recipe != null) {
                    if (!canShop) Text("Ce foyer est en lecture seule.")
                    if (feedback.isNotBlank())
                        Text(
                            feedback,
                            Modifier.semantics {
                                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                            },
                        )
                    if (added.isNotEmpty())
                        TextButton(courses, enabled = !saving) { Text("Voir ma liste de courses") }
                    Button(
                        {
                            saving = true
                            scope.launch {
                                try {
                                    val pending = selected.toList()
                                    add(pending.map { ingredients[it].getJSONObject("item") })
                                    added.addAll(pending)
                                    selected.clear()
                                    feedback = "${added.size} ingrédient(s) ajouté(s) aux courses."
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    feedback =
                                        "${added.size} ingrédient(s) ajouté(s). Réessayez pour les autres."
                                } finally {
                                    saving = false
                                }
                            }
                        },
                        enabled = canShop && !saving && selected.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (saving) "Ajout en cours…" else "Ajouter à ma liste de courses")
                    }
                }
            }
        }
    }
    if (selectCategory) {
        var filter by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { selectCategory = false },
            title = { Text("Catégorie") },
            text = {
                Column {
                    OutlinedTextField(
                        filter,
                        { filter = it },
                        label = { Text("Filtrer les catégories") },
                        singleLine = true,
                    )
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(
                            (listOf("") + categories).filter {
                                it.isEmpty() || it.contains(filter, true)
                            }
                        ) { c ->
                            TextButton({
                                category = c
                                query = typed.trim()
                                offset = 0
                                selectCategory = false
                            }) {
                                Text(c.ifEmpty { "Toutes les catégories" })
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ selectCategory = false }) { Text("Fermer") } },
        )
    }
}
