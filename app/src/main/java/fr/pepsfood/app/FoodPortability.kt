package fr.pepsfood.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun FoodPortability(
    account: String,
    snapshot: Snapshot,
    store: FoodStore,
    submit: (() -> JSONObject) -> Unit,
    report: (String) -> Unit,
) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val export =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null)
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            requireNotNull(c.contentResolver.openOutputStream(uri))
                                .bufferedWriter()
                                .use { it.write(JSONObject(snapshot.body).toString(2)) }
                        }
                        report("Export JSON enregistré.")
                    } catch (e: Exception) {
                        report("Enregistrement impossible.")
                    }
                }
        }
    OutlinedButton({ export.launch("pepsfood.json") }) { Text("Exporter mon foyer en JSON") }
    if (account == "local") return
    val guest by remember { store.dao.watch("local") }.collectAsState(null)
    val raw = guest ?: return
    val state = remember(raw) { JSONObject(raw.body) }
    val lots =
        state.getJSONObject("book").getJSONArray("lots").objects().filter {
            it.getInt("remaining") > 0
        }
    if (lots.isEmpty()) return
    var confirm by remember { mutableStateOf(false) }
    OutlinedButton({ confirm = true }) { Text("Importer le stock local") }
    if (confirm)
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Ajouter ${lots.size} lots à ce compte ?") },
            text = {
                Text(
                    "L’import reprend les quantités restantes. Les achats du mode local sont exclus des dépenses du compte."
                )
            },
            dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } },
            confirmButton = {
                TextButton({
                    confirm = false
                    submit {
                        val rows =
                            lots.map { lot ->
                                JSONObject().apply {
                                    for (k in
                                        listOf(
                                            "name",
                                            "gtin",
                                            "location",
                                            "unit",
                                            "quantity",
                                            "remaining",
                                            "expiry",
                                            "date",
                                            "price",
                                            "store",
                                            "brand",
                                        )) if (lot.has(k)) put(k, lot.get(k))
                                }
                            }
                        val hash =
                            MessageDigest.getInstance("SHA-256")
                                .digest(("PepsFood local/" + state.getString("id")).toByteArray())
                                .joinToString("") { "%02x".format(it) }
                        obj("type" to "import", "fingerprint" to hash, "lines" to JSONArray(rows))
                    }
                }) {
                    Text("Importer une fois")
                }
            },
        )
}
