package fr.pepsfood.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class FoodActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val prefs = remember { getSharedPreferences("appearance", MODE_PRIVATE) }
            var accent by remember {
                mutableStateOf(prefs.getString("accent", "Terracotta") ?: "Terracotta")
            }
            val colors =
                when {
                    accent == "Système" && android.os.Build.VERSION.SDK_INT >= 31 ->
                        if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
                    else -> kitchenColors(dark, accent == "Sauge")
                }
            MaterialTheme(colorScheme = colors, typography = kitchenTypography) {
                Surface(Modifier.fillMaxSize()) {
                    FoodApp(accent) { value ->
                        accent = value
                        prefs.edit().putString("accent", value).apply()
                    }
                }
            }
        }
    }
}

internal fun exact(value: String, scale: Int) =
    BigDecimal(value.trim().replace(',', '.')).movePointRight(scale).intValueExact()

internal fun quantity(n: Int) =
    BigDecimal.valueOf(n.toLong(), 3).stripTrailingZeros().toPlainString()

@Composable
internal fun field(label: String, initial: String = ""): MutableState<String> {
    val state = remember(initial) { mutableStateOf(initial) }
    OutlinedTextField(
        state.value,
        { state.value = it },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
    )
    return state
}

@Composable
internal fun choose(label: String, values: List<String>): Int {
    var index by remember(values) { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }, enabled = values.isNotEmpty()) {
            Text(label + " · " + values.getOrElse(index) { "Aucun" })
        }
        DropdownMenu(open, { open = false }) {
            values.forEachIndexed { i, v ->
                DropdownMenuItem(
                    { Text(v) },
                    {
                        index = i
                        open = false
                    },
                )
            }
        }
    }
    return index
}

@Composable
private fun FoodApp(accent: String, setAccent: (String) -> Unit) {
    val c = LocalContext.current
    val store = remember { FoodStore.get(c) }
    val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf(store.account()) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun run(job: suspend () -> Unit) {
        if (!busy)
            scope.launch {
                busy = true
                try {
                    error = ""
                    job()
                } catch (e: Exception) {
                    error = foodFailure(e)
                } finally {
                    busy = false
                }
            }
    }
    val tabs = listOf("Accueil", "Stocks", "Recettes", "Courses", "Plus")
    var tab by remember { mutableStateOf("Accueil") }
    val row =
        key(account) {
            account?.let { remember(it) { store.dao.watch(it) }.collectAsState(null).value }
        }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (account != null && row != null)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            tab == t,
                            { tab = t },
                            icon = {
                                Icon(
                                    androidx.compose.ui.res.painterResource(
                                        listOf(
                                            R.drawable.kitchen_home,
                                            R.drawable.kitchen_stock,
                                            R.drawable.kitchen_recipe,
                                            R.drawable.kitchen_shop,
                                            R.drawable.kitchen_more,
                                        )[i]
                                    ),
                                    null,
                                )
                            },
                            label = { Text(t, maxLines = 1) },
                        )
                    }
                }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad)
                .verticalScroll(key(tab, account) { rememberScrollState() })
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    androidx.compose.ui.res.painterResource(R.drawable.food_mono),
                    null,
                    Modifier.size(30.dp),
                    colorFilter =
                        androidx.compose.ui.graphics.ColorFilter.tint(
                            MaterialTheme.colorScheme.primary
                        ),
                )
                Text("PepsFood", style = MaterialTheme.typography.titleLarge)
            }
            if (error.isNotBlank())
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(error, Modifier.fillMaxWidth().padding(12.dp))
                }
            val id = account
            if (id == null) {
                KitchenHero(
                    "Votre cuisine",
                    "Retrouvez votre foyer avec PepsID ou commencez sur cet appareil.",
                )
                var supportsOidc by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    supportsOidc = runCatching { store.supportsOidc() }.getOrDefault(false)
                }
                if (supportsOidc) OidcSignIn({ account = it }, { error = it })
                val name = field("Identifiant PepsGoal")
                var password by remember { mutableStateOf("") }
                OutlinedTextField(
                    password,
                    { password = it },
                    label = { Text("Mot de passe") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                OutlinedButton({ run { account = store.guest() } }, enabled = !busy) {
                    Text("Utiliser sur cet appareil")
                }
                Button(
                    {
                        run {
                            account = store.login(name.value, password)
                            password = ""
                        }
                    },
                    enabled = !busy,
                ) {
                    Text("Se connecter")
                }
            } else
                key(id) {
                    var loading by remember { mutableStateOf(true) }
                    var syncMessage by remember { mutableStateOf("") }
                    suspend fun refresh() {
                        loading = true
                        syncMessage = ""
                        try {
                            store.sync(id)
                        } catch (e: Exception) {
                            if (e is kotlinx.coroutines.CancellationException) throw e
                            syncMessage = foodFailure(e)
                            if (e is java.io.IOException) store.schedule(id)
                        } finally {
                            loading = false
                        }
                    }
                    val queue by remember(id) { store.dao.changes(id) }.collectAsState(emptyList())
                    LaunchedEffect(id) { refresh() }
                    val b =
                        remember(row, queue) {
                            val preview =
                                queue.lastOrNull()?.preview?.takeIf {
                                    it.isNotBlank() && queue.none { p -> p.error.isNotBlank() }
                                }
                            preview?.let { JSONObject(it) }
                                ?: row?.let { JSONObject(it.body).getJSONObject("book") }
                        }
                    if (id == "local")
                        Text(
                            "Cuisine locale · sur cet appareil",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    if (b != null && tab != "Accueil")
                        Text(
                            mapOf(
                                "Stocks" to "Mon garde-manger",
                                "Recettes" to "Mon carnet",
                                "Courses" to "Mes courses",
                                "Plus" to "Mon foyer",
                            )[tab] ?: tab,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                    if (b != null && syncMessage.isNotEmpty()) Text(syncMessage)

                    var discard by remember { mutableStateOf(false) }
                    if (queue.isNotEmpty()) Text("${queue.size} modification(s) en attente")
                    queue
                        .firstOrNull()
                        ?.takeIf { it.error.isNotEmpty() }
                        ?.let {
                            Text(it.error)
                            OutlinedButton({ discard = true }) { Text("Revoir les modifications") }
                        }
                    if (discard)
                        AlertDialog(
                            onDismissRequest = { discard = false },
                            title = { Text("Écarter les modifications en attente ?") },
                            text = {
                                Text(
                                    "Les modifications déjà synchronisées figurent dans votre foyer."
                                )
                            },
                            confirmButton = {
                                TextButton({
                                    discard = false
                                    run { store.discard(id) }
                                }) {
                                    Text("Écarter la file locale")
                                }
                            },
                            dismissButton = {
                                TextButton({ discard = false }) { Text("Conserver") }
                            },
                        )
                    val submit: (() -> JSONObject) -> Unit = { build ->
                        run {
                            store.stage(id, build())
                            try {
                                store.sync(id)
                                error = "Modification enregistrée."
                            } catch (e: java.io.IOException) {
                                error =
                                    "Enregistré sur cet appareil. Envoi à la prochaine connexion."
                            }
                        }
                    }
                    if (b == null) {
                        KitchenHero(
                            "Ma cuisine",
                            if (loading) "Ouverture de votre foyer…"
                            else "Votre foyer connecté est indisponible.",
                        )
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else {
                            Text(syncMessage.ifBlank { "Le foyer n’a pas encore été chargé." })
                            Button({ run { refresh() } }, enabled = !busy) { Text("Réessayer") }
                            KitchenTile(
                                "Ouvrir ma cuisine locale",
                                "Les données locales sont séparées de votre foyer PepsID.",
                            ) {
                                run {
                                    account = store.guest()
                                    tab = "Accueil"
                                }
                            }
                        }
                    }
                    if (b != null) {
                        val lots =
                            b.getJSONArray("lots")
                                .objects()
                                .filter { it.getInt("remaining") > 0 }
                                .sortedBy {
                                    if (it.isNull("date")) "9999" else it.getString("date")
                                }
                        val today = LocalDate.now(ZoneId.of(b.getString("zone")))
                        when (tab) {
                            "Accueil" -> {

                                val soon =
                                    lots.filter {
                                        !it.isNull("date") &&
                                            it.getString("date") <= today.plusDays(3).toString()
                                    }
                                val date =
                                    today.format(
                                        java.time.format.DateTimeFormatter.ofPattern(
                                            "EEEE d MMMM",
                                            java.util.Locale.FRENCH,
                                        )
                                    )
                                KitchenHero("Ma cuisine", date.replaceFirstChar { it.uppercase() })
                                val items =
                                    b.getJSONArray("items").objects().count {
                                        !it.getBoolean("checked")
                                    }
                                KitchenTile(
                                    "Mon garde-manger",
                                    if (lots.isEmpty()) "Ajouter mon premier lot"
                                    else "${lots.size} lots en stock",
                                ) {
                                    tab = "Stocks"
                                }
                                KitchenTile(
                                    "Mes courses",
                                    if (items == 0) "Préparer ma liste"
                                    else "$items articles à prendre",
                                ) {
                                    tab = "Courses"
                                }
                                Text(
                                    "Dates à surveiller",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                if (soon.isEmpty())
                                    Text("Aucun lot à échéance dans les trois jours.")
                                soon.forEach {
                                    Text(
                                        it.getString("name") +
                                            " · " +
                                            it.getString("expiry") +
                                            " " +
                                            it.getString("date")
                                    )
                                }
                                Text("${lots.count{it.isNull("date")}} lot(s) sans date renseignée")
                            }
                            "Stocks" -> {
                                KitchenSection("Ajouter un produit", lots.isEmpty()) {
                                    key(b.getJSONArray("lots").length()) {
                                        StockForm(b, submit) { error = it }
                                    }
                                }
                                if (lots.isEmpty()) Text("Votre stock est vide.")
                                val filter =
                                    if (lots.isNotEmpty()) field("Chercher dans mon stock").value
                                    else ""
                                val hits =
                                    if (filter.isNotBlank())
                                        rememberSearch(b, filter)
                                            ?.optJSONArray("matches")
                                            ?.objects()
                                            ?.map { it.optString("id") } ?: emptyList()
                                    else emptyList()
                                val inferred = inventoryCategories(b)
                                fun group(l: JSONObject) =
                                    l.optString("category").ifBlank {
                                        inferred.optString(l.getString("product"), "Autre")
                                    }
                                var categoryFilter by remember { mutableStateOf("") }
                                val groups = lots.map(::group).distinct().sorted()
                                if (groups.isNotEmpty())
                                    selection(
                                        "Filtrer par catégorie",
                                        listOf("Toutes les catégories") + groups,
                                        categoryFilter.ifBlank { "Toutes les catégories" },
                                    ) {
                                        categoryFilter = if (it in groups) it else ""
                                    }
                                val visible =
                                    lots.filter {
                                        (categoryFilter.isBlank() || group(it) == categoryFilter) &&
                                            (filter.isBlank() ||
                                                it.getString("name").contains(filter, true) ||
                                                group(it).contains(filter, true) ||
                                                it.getString("product") in hits)
                                    }
                                if (
                                    (filter.isNotBlank() || categoryFilter.isNotBlank()) &&
                                        visible.isEmpty()
                                )
                                    Text("Aucun produit trouvé.")
                                visible.forEach { l ->
                                    Row(
                                        verticalAlignment =
                                            androidx.compose.ui.Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        FoodArt(
                                            productArt(l.getString("name")),
                                            Modifier.size(52.dp),
                                        )
                                        Text(
                                            l.getString("name") +
                                                " · " +
                                                quantity(l.getInt("remaining")) +
                                                " " +
                                                l.getString("unit") +
                                                " · " +
                                                l.getString("location") +
                                                " · " +
                                                group(l) +
                                                " · " +
                                                (if (l.isNull("date")) "Date inconnue"
                                                else
                                                    l.getString("expiry") +
                                                        " " +
                                                        l.getString("date"))
                                        )
                                    }
                                }
                                if (lots.isNotEmpty())
                                    KitchenSection("Étiquettes des produits") {
                                        ProductFacts(b, submit)
                                    }
                                if (lots.isNotEmpty()) {
                                    val lot =
                                        lots[
                                            choose(
                                                "Lot",
                                                lots.map {
                                                    it.getString("name") +
                                                        " · " +
                                                        it.optString("date")
                                                },
                                            )]
                                    val amount = field("Quantité à retirer")
                                    val kinds =
                                        listOf(
                                            "perte",
                                            "consommation",
                                            "transfert",
                                            "ouverture",
                                            "congélation",
                                            "décongélation",
                                            "correction",
                                        )
                                    val kind = kinds[choose("Mouvement", kinds)]
                                    val reason = field("Motif de la perte ou correction")
                                    val destination =
                                        field("Espace de destination", lot.getString("location"))
                                    Button({
                                        submit {
                                            obj(
                                                    "type" to "move",
                                                    "lot" to lot.getString("id"),
                                                    "kind" to kind,
                                                    "quantity" to exact(amount.value, 3),
                                                )
                                                .apply {
                                                    if (reason.value.isNotBlank())
                                                        put("reason", reason.value)
                                                    if (kind == "transfert")
                                                        put("location", destination.value)
                                                }
                                        }
                                    }) {
                                        Text("Confirmer le mouvement")
                                    }
                                }
                            }
                            "Courses" -> {
                                val items = b.getJSONArray("items").objects()
                                if (items.isEmpty()) Text("Votre liste est vide.")
                                for (item in items) {
                                    val itemId = item.getString("id")
                                    val pending =
                                        queue
                                            .map { JSONObject(it.request).getJSONObject("action") }
                                            .lastOrNull {
                                                it.optString("type") == "check" &&
                                                    it.optString("id") == itemId
                                            }
                                    val checked =
                                        pending?.getBoolean("checked") ?: item.getBoolean("checked")
                                    Row {
                                        Checkbox(
                                            checked,
                                            { v ->
                                                submit {
                                                    obj(
                                                        "type" to "check",
                                                        "id" to itemId,
                                                        "checked" to v,
                                                    )
                                                }
                                            },
                                        )
                                        Text(
                                            if (
                                                item.getInt("quantity") == 1000 &&
                                                    item.getString("unit") == "pièce" &&
                                                    item
                                                        .getString("name")
                                                        .firstOrNull()
                                                        ?.isDigit() == true
                                            )
                                                item.getString("name")
                                            else
                                                item.getString("name") +
                                                    " · " +
                                                    quantity(item.getInt("quantity")) +
                                                    " " +
                                                    item.getString("unit")
                                        )
                                    }
                                }
                                val name = field("Article")
                                val qty = field("Quantité", "1")
                                val unit = unitChoice()
                                Button({
                                    submit {
                                        obj(
                                            "type" to "item",
                                            "item" to
                                                obj(
                                                    "name" to name.value,
                                                    "quantity" to exact(qty.value, 3),
                                                    "unit" to unit,
                                                    "list" to "Courses",
                                                ),
                                        )
                                    }
                                }) {
                                    Text("Ajouter à la liste")
                                }
                                OutlinedButton({
                                    submit { obj("type" to "generate", "list" to "Courses") }
                                }) {
                                    Text("Calculer les besoins du menu")
                                }
                                KitchenSection("Prix par magasin") { FoodInsights(b, "prices") }
                            }
                            "Recettes" -> {
                                RecipeCatalog(
                                    id,
                                    row?.let { JSONObject(it.body).getString("id") }.orEmpty(),
                                    store,
                                ) {
                                    tab = "Courses"
                                }
                                Kitchen(b, today, submit)
                            }
                            "Plus" -> {
                                Text("Couleur d’accent · " + accent)
                                Row {
                                    (if (android.os.Build.VERSION.SDK_INT >= 31)
                                            listOf("Terracotta", "Sauge", "Système")
                                        else listOf("Terracotta", "Sauge"))
                                        .forEach { color ->
                                            TextButton({ setAccent(color) }) { Text(color) }
                                        }
                                }
                                var alerts by
                                    remember(id) {
                                        mutableStateOf(
                                            c.getSharedPreferences("alerts", 0)
                                                .getBoolean(id, false)
                                        )
                                    }
                                val permission =
                                    androidx.activity.compose.rememberLauncherForActivityResult(
                                        androidx.activity.result.contract.ActivityResultContracts
                                            .RequestPermission()
                                    ) { granted ->
                                        alerts = granted
                                        FoodReminder.set(c, id, granted)
                                    }
                                Row {
                                    Checkbox(
                                        alerts,
                                        { value ->
                                            if (value && android.os.Build.VERSION.SDK_INT >= 33)
                                                permission.launch(
                                                    android.Manifest.permission.POST_NOTIFICATIONS
                                                )
                                            else {
                                                alerts = value
                                                FoodReminder.set(c, id, value)
                                            }
                                        },
                                    )
                                    Text("Rappel groupé des dates entre 9 h et 20 h")
                                }
                                if (id != "local") {
                                    var homes by remember {
                                        mutableStateOf(emptyList<JSONObject>())
                                    }
                                    OutlinedButton({ run { homes = store.households(id) } }) {
                                        Text("Mes foyers et invitations")
                                    }
                                    homes.forEach { h ->
                                        TextButton({
                                            run {
                                                store.selectHousehold(
                                                    id,
                                                    h.getString("id"),
                                                    !h.getBoolean("accepted"),
                                                )
                                                tab = "Accueil"
                                            }
                                        }) {
                                            Text(
                                                if (h.getBoolean("personal"))
                                                    "Ouvrir mon foyer personnel"
                                                else
                                                    (if (h.getBoolean("accepted")) "Ouvrir"
                                                    else "Accepter") +
                                                        " · foyer " +
                                                        h.getString("id").take(8) +
                                                        " · " +
                                                        h.getString("role")
                                            )
                                        }
                                    }
                                }
                                row?.let {
                                    FoodPortability(id, it, store, submit) { msg -> error = msg }
                                }
                                ReceiptForm(b.optString("currency", "EUR"), submit) { error = it }
                                FoodInsights(b, "report")
                                val enabled = b.getBoolean("summary")
                                val zone = field("Fuseau horaire", b.getString("zone"))
                                val currencies =
                                    (listOf(b.optString("currency", "EUR")) +
                                            listOf("EUR", "CHF", "CAD", "USD"))
                                        .distinct()
                                val currency = currencies[choose("Devise du foyer", currencies)]
                                OutlinedButton({
                                    submit {
                                        ZoneId.of(zone.value)
                                        obj(
                                            "type" to "preferences",
                                            "summary" to enabled,
                                            "zone" to zone.value,
                                            "currency" to currency,
                                        )
                                    }
                                }) {
                                    Text("Enregistrer les préférences")
                                }
                                if (id != "local")
                                    Row {
                                        Checkbox(
                                            enabled,
                                            { v ->
                                                submit {
                                                    obj(
                                                        "type" to "preferences",
                                                        "summary" to v,
                                                        "zone" to b.getString("zone"),
                                                    )
                                                }
                                            },
                                        )
                                        Text("Partager mon résumé avec Peps Suite")
                                    }
                                Text("Achats confirmés · " + b.getJSONArray("spending").length())
                                Text(
                                    "Repas maison · " +
                                        b.getJSONArray("meals").objects().count {
                                            !it.getBoolean("reversed")
                                        }
                                )
                                Text(
                                    "Les données alimentaires restent dans PepsFood. La DDM concerne la qualité. Une DLC dépassée exclut le lot des recettes."
                                )
                            }
                        }
                    }
                    if (tab == "Plus" || b == null) {
                        if (id == "local" && store.hasSavedAccount())
                            OutlinedButton({
                                run {
                                    account = store.returnToAccount()
                                    tab = "Accueil"
                                }
                            }) {
                                Text("Retrouver mon foyer PepsID")
                            }
                        if (id != "local" && b != null)
                            OutlinedButton({ run { refresh() } }) { Text("Synchroniser") }
                        TextButton({
                            run {
                                try {
                                    FoodReminder.set(c, id, false)
                                    store.logout()
                                } finally {
                                    account = null
                                    tab = "Accueil"
                                }
                            }
                        }) {
                            Text("Se déconnecter")
                        }
                    }
                }
        }
    }
}

@Composable
private fun unitChoice(): String {
    val values = listOf("pièce", "g", "kg", "ml", "cl", "l")
    return values[choose("Unité", values)]
}

@Composable
private fun StockForm(
    book: JSONObject,
    submit: (() -> JSONObject) -> Unit,
    report: (String) -> Unit,
) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val name = field("Produit")
    val result = rememberSearch(book, name.value)
    val suggested = result?.optString("category", "Autre") ?: "Autre"
    var category by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var gtin by remember { mutableStateOf("") }
    var selectedName by remember { mutableStateOf("") }
    val picked = name.value == selectedName
    if (!picked && name.value.length >= 2)
        result?.optJSONArray("matches")?.objects()?.take(4)?.forEach { p ->
            TextButton({
                name.value = p.getString("name")
                selectedName = name.value
                gtin = if (p.isNull("gtin")) "" else p.getString("gtin")
                brand = if (p.isNull("brand")) "" else p.getString("brand")
                category = p.getString("category")
            }) {
                FoodArt(productArt(p.getString("name")), Modifier.size(34.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    p.getString("name") +
                        (if (p.isNull("brand")) "" else " · " + p.getString("brand"))
                )
            }
        }
    val qty = field("Quantité", "1")
    val unit = unitChoice()
    val auto = "Automatique · " + suggested
    val choices =
        result?.optJSONArray("categories")?.let { arr ->
            (0 until arr.length()).map { arr.getString(it) }
        } ?: emptyList()
    selection("Catégorie", listOf(auto) + choices, category.ifEmpty { auto }) {
        category = if (it == auto) "" else it
    }
    var loc by remember { mutableStateOf("Frigo") }
    var date by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("inconnue") }
    var price by remember { mutableStateOf("") }
    var shop by remember { mutableStateOf("") }
    KitchenSection("Détails facultatifs") {
        OutlinedTextField(loc, { loc = it }, label = { Text("Espace") })
        selection("Type de date", listOf("inconnue", "DLC", "DDM"), type) { type = it }
        OutlinedTextField(date, { date = it }, label = { Text("Date (AAAA-MM-JJ)") })
        OutlinedTextField(
            price,
            { price = it },
            label = { Text("Prix du lot (" + book.optString("currency", "EUR") + ")") },
        )
        OutlinedTextField(shop, { shop = it }, label = { Text("Magasin") })
        OutlinedTextField(
            gtin,
            {
                gtin = it
                selectedName = name.value
            },
            label = { Text("Code-barres") },
        )
        OutlinedButton({
            GmsBarcodeScanning.getClient(c)
                .startScan()
                .addOnSuccessListener {
                    gtin = it.rawValue.orEmpty()
                    selectedName = name.value
                }
                .addOnFailureListener { report("Scanner indisponible. Saisissez le code-barres.") }
        }) {
            Text("Scanner le code-barres")
        }
        OutlinedButton(
            {
                scope.launch {
                    try {
                        val p = FoodStore.get(c).lookup(gtin)
                        if (!p.isNull("name")) {
                            name.value = p.getString("name")
                            selectedName = name.value
                            brand = if (p.isNull("brand")) "" else p.getString("brand")
                            category = ""
                        } else report("Produit inconnu. Saisissez son nom.")
                    } catch (e: Exception) {
                        report(foodFailure(e))
                    }
                }
            },
            enabled = gtin.isNotBlank() && FoodStore.get(c).account() != "local",
        ) {
            Text("Rechercher dans Open Food Facts")
        }
        Text("Open Food Facts · ODbL", style = MaterialTheme.typography.bodySmall)
    }
    Button(
        {
            submit {
                obj(
                    "type" to "purchase",
                    "line" to
                        obj(
                                "name" to name.value,
                                "gtin" to
                                    gtin.takeIf {
                                        (picked || selectedName.isBlank()) && it.isNotBlank()
                                    },
                                "unit" to unit,
                                "quantity" to exact(qty.value, 3),
                                "location" to loc,
                                "expiry" to type,
                                "date" to date.ifBlank { null },
                                "price" to price.takeIf { it.isNotBlank() }?.let { exact(it, 2) },
                            )
                            .apply {
                                put("category", category.ifBlank { suggested })
                                if (picked && brand.isNotBlank()) put("brand", brand)
                                if (shop.isNotBlank()) put("store", shop)
                            },
                )
            }
        },
        enabled =
            name.value.isNotBlank() &&
                (result != null || category.isNotBlank()) &&
                runCatching { exact(qty.value, 3) > 0 }.getOrDefault(false),
    ) {
        Text("Ajouter au stock")
    }
}

@Composable
private fun Kitchen(b: JSONObject, today: LocalDate, submit: (() -> JSONObject) -> Unit) {
    val products = b.getJSONArray("products").objects()
    val recipes = b.getJSONArray("recipes").objects()
    RecipeAssistant(b, today, submit)
    if (products.isNotEmpty())
        KitchenSection("Écrire une recette") {
            val title = field("Nom de la recette")
            val portions = field("Portions", "1")
            val p = products[choose("Ingrédient", products.map { it.getString("name") })]
            val qty = field("Quantité pour la recette", "1")
            val unit = unitChoice()
            var ingredients by remember { mutableStateOf(listOf<JSONObject>()) }
            var invalid by remember { mutableStateOf(false) }
            OutlinedButton({
                runCatching {
                        obj(
                            "product" to p.getString("id"),
                            "quantity" to exact(qty.value, 3),
                            "unit" to unit,
                        )
                    }
                    .onSuccess {
                        ingredients = ingredients + it
                        invalid = false
                    }
                    .onFailure { invalid = true }
            }) {
                Text("Ajouter cet ingrédient")
            }
            if (invalid) Text("Vérifiez la quantité.")
            Text("${ingredients.size} ingrédient(s) ajouté(s)")
            val steps = field("Étapes, une par ligne")
            val time = field("Durée (min)", "15")
            Button(
                {
                    submit {
                        obj(
                            "type" to "recipe",
                            "recipe" to
                                obj(
                                    "name" to title.value,
                                    "servings" to portions.value.toInt(),
                                    "ingredients" to JSONArray(ingredients),
                                    "steps" to
                                        JSONArray(steps.value.lines().filter { it.isNotBlank() }),
                                    "minutes" to time.value.toInt(),
                                ),
                        )
                    }
                },
                enabled = ingredients.isNotEmpty(),
            ) {
                Text("Enregistrer la recette")
            }
        }
    if (recipes.isNotEmpty()) {
        val recipe = recipes[choose("Recette", recipes.map { it.getString("name") })]
        FoodArt(recipeArt(recipe.getString("name")), Modifier.size(112.dp))
        key(recipe.getString("id")) { CookingMode(recipe) }
        FoodInsights(b, "match", recipe)
        FoodInsights(b, "preview", submit = submit)
        if (b.getJSONArray("entries").objects().any { !it.isNull("prepDay") })
            FoodInsights(b, "batch")
        val steps = recipe.getJSONArray("steps")
        for (i in 0 until steps.length()) Text("${i+1}. " + steps.getString(i))
        val date = field("Jour du repas", today.toString())
        val plannedPortions = field("Portions du repas", recipe.getInt("servings").toString())
        val slots = listOf("matin", "midi", "soir")
        val slot = slots[choose("Service", slots)]
        val takeaway = choose("Lieu du repas", listOf("Sur place", "À emporter")) == 1
        val prep = field("Jour de préparation groupée (facultatif, AAAA-MM-JJ)")
        Button({
            submit {
                obj(
                    "type" to "plan",
                    "entry" to
                        obj(
                                "recipe" to recipe.getString("id"),
                                "day" to date.value,
                                "slot" to slot,
                                "servings" to plannedPortions.value.toInt(),
                                "takeaway" to takeaway,
                            )
                            .apply { if (prep.value.isNotBlank()) put("prepDay", prep.value) },
                )
            }
        }) {
            Text("Planifier")
        }
    }
    for (e in b.getJSONArray("entries").objects().filter { !it.getBoolean("done") }) {
        val r = recipes.first { it.getString("id") == e.getString("recipe") }
        key(e.getString("id")) {
            Text(
                e.getString("day") +
                    " · " +
                    e.getString("slot") +
                    " · " +
                    r.getString("name") +
                    (if (e.optBoolean("takeaway")) " · à emporter" else "") +
                    (if (e.isNull("prepDay")) "" else " · préparation " + e.getString("prepDay")),
                style = MaterialTheme.typography.titleMedium,
            )
            val actual = JSONArray()
            for (i in r.getJSONArray("ingredients").objects()) {
                val name =
                    products
                        .first { it.getString("id") == i.getString("product") }
                        .getString("name")
                val q =
                    field(
                        name + " utilisé (" + i.getString("unit") + ")",
                        quantity(
                            kotlin.math
                                .ceil(
                                    i.getInt("quantity").toDouble() * e.getInt("servings") /
                                        r.getInt("servings")
                                )
                                .toInt()
                        ),
                    )
                actual.put(
                    obj(
                        "product" to i.getString("product"),
                        "unit" to i.getString("unit"),
                        "quantity" to runCatching { exact(q.value, 3) }.getOrDefault(0),
                    )
                )
            }
            val leftover = field("Nom du reste (facultatif)")
            val leftoverAmount = field("Portions restantes")
            Button({
                submit {
                    obj("type" to "complete", "entry" to e.getString("id"), "used" to actual)
                        .apply {
                            if (leftover.value.isNotBlank())
                                put(
                                    "leftover",
                                    obj(
                                        "name" to leftover.value,
                                        "quantity" to exact(leftoverAmount.value, 3),
                                        "unit" to "pièce",
                                        "location" to "Frigo",
                                        "gtin" to null,
                                        "expiry" to "inconnue",
                                        "date" to null,
                                        "price" to null,
                                    ),
                                )
                        }
                }
            }) {
                Text("Confirmer les quantités utilisées")
            }
        }
    }
    b.getJSONArray("meals")
        .objects()
        .filter { !it.getBoolean("reversed") }
        .forEach { m ->
            OutlinedButton({ submit { obj("type" to "reverse", "meal" to m.getString("id")) } }) {
                Text("Annuler le repas validé")
            }
        }
}
