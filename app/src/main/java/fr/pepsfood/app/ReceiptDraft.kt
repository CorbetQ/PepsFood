package fr.pepsfood.app

import java.math.BigDecimal
import java.time.LocalDate

/** Transcription modifiable. Seuls les libellés explicites alimentent les totaux. */
internal data class ReceiptDraft(
    val store: String,
    val date: String?,
    val lines: List<String>,
    val total: String,
    val discount: String,
    val vat: String,
)

internal fun parseReceipt(text: String): ReceiptDraft {
    val rows = text.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    val priced =
        Regex("""^(.+?)\s+(-?\d+[.,]\d{2})\s*(?:€|EUR|CHF|CAD|USD)?$""", RegexOption.IGNORE_CASE)
    val multi = Regex("""^(\d+)\s*[x×]\s+(.+)$""", RegexOption.IGNORE_CASE)
    val discountLabel = Regex("""^(?:remise|réduction|rabais)\b.*""", RegexOption.IGNORE_CASE)
    val vatLabel = Regex("""^(?:dont\s+|total\s+)?tva\b.*""", RegexOption.IGNORE_CASE)
    val totalLabel =
        Regex(
            """^(?:total(?:\s+(?:ttc|à payer|payé))?|net à payer)\s*[:.]?$""",
            RegexOption.IGNORE_CASE,
        )
    var total = ""
    var discount = BigDecimal.ZERO
    var vat = ""
    val lines = mutableListOf<String>()
    for (row in rows) {
        val (_, label, price) = priced.matchEntire(row)?.groupValues ?: continue
        when {
            vatLabel.matches(label) -> {
                // Avec plusieurs taux, seul un total de TVA explicite est reporté.
                if (!label.contains('%')) vat = price
            }
            totalLabel.matches(label) -> total = price
            discountLabel.matches(label) -> discount += BigDecimal(price.replace(',', '.')).abs()
            Regex(
                    """^(?:sous.total|total|carte|cb|espèces|rendu|monnaie|chèque)\b.*""",
                    RegexOption.IGNORE_CASE,
                )
                .matches(label) -> continue
            !price.startsWith('-') -> {
                val match = multi.matchEntire(label)
                lines +=
                    (match?.groupValues?.get(2) ?: label) +
                        " | " +
                        (match?.groupValues?.get(1) ?: "1") +
                        " | " +
                        price
            }
        }
    }
    val dateParts = Regex("""\b(\d{2})/(\d{2})/(\d{4})\b""").find(text)?.groupValues
    val date =
        dateParts?.let {
            runCatching { LocalDate.of(it[3].toInt(), it[2].toInt(), it[1].toInt()).toString() }
                .getOrNull()
        }
    return ReceiptDraft(
        rows.firstOrNull().orEmpty(),
        date,
        lines,
        total,
        discount.toPlainString(),
        vat,
    )
}
