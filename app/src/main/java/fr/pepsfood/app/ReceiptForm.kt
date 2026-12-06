package fr.pepsfood.app

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.security.MessageDigest
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private suspend fun receiptImage(context: Context, uri: Uri): InputImage =
    withContext(Dispatchers.IO) {
        val bytes =
            context.contentResolver.openInputStream(uri)!!.use { stream ->
                val buffer = java.io.ByteArrayOutputStream()
                val block = ByteArray(8192)
                while (true) {
                    val n = stream.read(block)
                    if (n < 0) break
                    require(buffer.size() + n <= 8_000_000) { "Photo limitée à 8 Mo." }
                    buffer.write(block, 0, n)
                }
                buffer.toByteArray()
            }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Image illisible." }
        val options = BitmapFactory.Options()
        while (
            maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize.coerceAtLeast(1) > 2400
        ) options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        InputImage.fromBitmap(
            requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)),
            0,
        )
    }

@Composable
internal fun ReceiptForm(
    currency: String,
    submit: (() -> JSONObject) -> Unit,
    report: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = !open }) { Text(if (open) "Fermer le ticket" else "Ajouter un ticket") }
    if (!open) return
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var store by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var lines by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null)
                scope.launch {
                    try {
                        val image = receiptImage(c, uri)
                        val recognizer =
                            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                        recognizer
                            .process(image)
                            .addOnSuccessListener { result ->
                                val raw =
                                    result.text.lines().map { it.trim() }.filter { it.isNotBlank() }
                                store = raw.firstOrNull().orEmpty()
                                val price = Regex("""^(.+?)\s+(\d+[.,]\d{2})\s*€?$""")
                                val values = raw.mapNotNull { price.matchEntire(it)?.groupValues }
                                total =
                                    values
                                        .lastOrNull { it[1].contains("total", true) }
                                        ?.get(2)
                                        .orEmpty()
                                lines =
                                    values
                                        .filterNot {
                                            it[1].contains(
                                                Regex(
                                                    "total|tva|cb|remise",
                                                    RegexOption.IGNORE_CASE,
                                                )
                                            )
                                        }
                                        .joinToString("\n") { it[1] + " | 1 | " + it[2] }
                                Regex("""\b(\d{2})/(\d{2})/(\d{4})\b""").find(result.text)?.let {
                                    date =
                                        it.groupValues[3] +
                                            "-" +
                                            it.groupValues[2] +
                                            "-" +
                                            it.groupValues[1]
                                }
                            }
                            .addOnFailureListener {
                                report("Lecture impossible. Saisissez les lignes du ticket.")
                            }
                            .addOnCompleteListener { recognizer.close() }
                    } catch (e: Exception) {
                        report(e.message ?: "Photo illisible.")
                    }
                }
        }
    Text("Vérifiez les lignes avant de confirmer. La photo est lue sur cet appareil.")
    OutlinedButton({ launcher.launch("image/*") }) { Text("Lire une photo de ticket") }
    OutlinedTextField(store, { store = it }, label = { Text("Enseigne") })
    OutlinedTextField(date, { date = it }, label = { Text("Date (AAAA-MM-JJ)") })
    val ref = field("Référence de transaction")
    OutlinedTextField(
        lines,
        { lines = it },
        label = { Text("Produit | quantité en pièces | montant ($currency)") },
    )
    val other = field("Montant non alimentaire ($currency)", "0")
    val discount = field("Remise globale ($currency)", "0")
    OutlinedTextField(total, { total = it }, label = { Text("Total payé ($currency)") })
    Button({
        submit {
            val parsed =
                lines
                    .lines()
                    .filter { it.isNotBlank() }
                    .map {
                        val cells = it.split('|').map(String::trim)
                        require(cells.size == 3) { "Trois colonnes sont requises par ligne." }
                        obj(
                            "name" to cells[0],
                            "quantity" to exact(cells[1], 3),
                            "price" to exact(cells[2], 2),
                            "unit" to "pièce",
                            "gtin" to null,
                            "expiry" to "inconnue",
                            "date" to null,
                            "location" to "Placard",
                            "store" to store.trim(),
                        )
                    }
            require(ref.value.isNotBlank()) { "Indiquez la référence du ticket." }
            val fingerprint =
                MessageDigest.getInstance("SHA-256")
                    .digest(
                        JSONArray(
                                listOf(
                                    date,
                                    store.trim().lowercase(),
                                    ref.value.trim(),
                                    exact(total, 2),
                                )
                            )
                            .toString()
                            .toByteArray()
                    )
                    .joinToString("") { "%02x".format(it) }
            obj(
                "type" to "receipt",
                "fingerprint" to fingerprint,
                "transaction" to store.trim() + " / " + ref.value.trim(),
                "day" to date,
                "total" to exact(total, 2),
                "other" to exact(other.value, 2),
                "discount" to exact(discount.value, 2),
                "lines" to JSONArray(parsed),
            )
        }
    }) {
        Text("Confirmer le ticket corrigé")
    }
}
