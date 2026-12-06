package fr.pepsfood.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalAssistantTest {
    @get:Rule val ui = createAndroidComposeRule<FoodActivity>()

    @Test
    fun findProductCorrectTypoAndConfirmRecipeInAirplaneMode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("guest", 0)
        val store = FoodStore.get(context)
        fun book() = runBlocking {
            store.dao.snapshot("local")?.let { JSONObject(it.body).getJSONObject("book") }
        }
        fun waitText(text: String) {
            ui.waitUntil(30000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        }
        try {
            SessionVault(context).clear()
            preferences.edit().clear().commit()
            ui.activityRule.scenario.recreate()
            ui.onNodeWithText("Utiliser sur cet appareil").performScrollTo().performClick()
            waitText("Stocks")
            ui.onNodeWithText("Stocks").performClick()
            if (ui.onAllNodesWithText("Produit").fetchSemanticsNodes().isEmpty())
                ui.onNodeWithText("Ajouter un produit").performScrollTo().performClick()
            ui.onNodeWithText("Produit").performScrollTo().performTextInput("courgete")
            waitText("Courgette")
            ui.onNodeWithText("Courgette").performScrollTo().performClick()
            ui.onNodeWithText("Ajouter au stock").performScrollTo().performClick()
            ui.waitUntil(30000) {
                book()?.getJSONArray("lots")?.objects()?.any {
                    it.optString("name") == "Courgette" && it.optString("category") == "Légumes"
                } == true
            }
            val before = book()!!
            ui.onNodeWithText("Recettes").performClick()
            ui.onNodeWithText("Envie ou plat (facultatif)")
                .performScrollTo()
                .performTextInput("soupe")
            ui.onNodeWithText("Proposer des ingrédients à acheter").performScrollTo().performClick()
            ui.onNodeWithText("Ville ou code postal pour les prix").performScrollTo().performTextInput("38000")
            ui.onNodeWithText("Proposer une recette").performScrollTo().performClick()
            waitText("Brouillon")
            ui.onNodeWithText("Achats facultatifs · au choix").assertExists()
            assertTrue(ui.onAllNodesWithText(" · 120 g", substring = true).fetchSemanticsNodes().isNotEmpty())
            assertTrue(ui.onAllNodes(hasText("38000 ·", substring = true) or
                hasText("Prix local indisponible")).fetchSemanticsNodes().isNotEmpty())
            assertEquals(
                before.getJSONArray("recipes").length(),
                book()!!.getJSONArray("recipes").length(),
            )
            ui.onNodeWithText("Enregistrer la recette").performScrollTo().performClick()
            ui.waitUntil(30000) {
                book()!!.getJSONArray("recipes").length() > before.getJSONArray("recipes").length()
            }
            assertEquals(
                before.getJSONArray("lots").toString(),
                book()!!.getJSONArray("lots").toString(),
            )
        } finally {
            preferences.edit().clear().commit()
        }
    }
}
