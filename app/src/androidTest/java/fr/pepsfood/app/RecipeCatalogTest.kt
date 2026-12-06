package fr.pepsfood.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecipeCatalogTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun choisirUnIngredientEtOuvrirLesCourses() {
        val added = mutableListOf<JSONObject>()
        var opened = false
        val card =
            JSONObject(
                """{"title":"Crêpes","id":"crepes","categories":["Desserts"],"ingredients":["PÂTE :","250 g de farine","20 cl de lait"],"steps":["Mélanger."],"license":"Test","url":"","source":"Test"}"""
            )
        ui.setContent {
            MaterialTheme {
                CatalogDialog(
                    read = { path ->
                        when (path) {
                            "/categories" -> JSONObject("""{"items":[{"category":"Desserts"}]}""")
                            "/crepes" -> card
                            else -> JSONObject().put("items", JSONArray().put(card))
                        }
                    },
                    writable = { true },
                    add = { added.addAll(it) },
                    close = {},
                    courses = { opened = true },
                )
            }
        }
        fun waitFor(text: String) {
            ui.waitUntil(20000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        }
        waitFor("Crêpes")
        ui.onNodeWithText("Crêpes").performClick()
        waitFor("Tout désélectionner")
        ui.onNodeWithText("Tout désélectionner").performClick()
        ui.onNodeWithText("250 g de farine").performScrollTo().performClick()
        ui.onNodeWithText("Ajouter à ma liste de courses").performClick()
        waitFor("Voir ma liste de courses")
        ui.onNodeWithText("Voir ma liste de courses").performClick()
        ui.runOnIdle {
            assertTrue(opened)
            assertEquals(1, added.size)
            assertEquals("farine", added.single().getString("name"))
            assertEquals(250000, added.single().getInt("quantity"))
        }
    }
}
