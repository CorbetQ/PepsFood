package fr.pepsfood.app

import org.junit.Assert.*
import org.junit.Test

class ReceiptDraftTest {
    @Test
    fun taxesAndPaymentAreNeverStockItems() {
        val d =
            parseReceipt(
                "Mon magasin\n05/12/2026\n2 x Pommes 3,60\nRemise fruit -0,20\nPain 1,10\nTotal TTC 4,50\nDont TVA 0,23\nCB 4,50"
            )
        assertEquals(listOf("Pommes | 2 | 3,60", "Pain | 1 | 1,10"), d.lines)
        assertEquals("4,50", d.total)
        assertEquals("0.20", d.discount)
        assertEquals("0,23", d.vat)
        assertEquals("2026-12-05", d.date)
        val missing = parseReceipt("Boutique\n31/02/2025\nTVA 5% 0,10")
        assertNull(missing.date)
        assertEquals("", missing.vat)
        assertEquals("", missing.total)
    }
}
