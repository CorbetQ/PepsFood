package fr.pepsfood.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalKitchenTest {
    @get:Rule val ui = createAndroidComposeRule<FoodActivity>()

    @Test
    fun unavailableHouseholdCanOpenSeparateLocalKitchenAndReturn() {
        val c =
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val vault = SessionVault(c)
        val prefs = c.getSharedPreferences("guest", android.content.Context.MODE_PRIVATE)
        val account = java.util.UUID.randomUUID().toString()
        try {
            prefs.edit().clear().commit()
            vault.write(account, "test-offline", "test-offline-refresh")
            ui.activityRule.scenario.recreate()
            ui.waitUntil(45000) {
                ui.onAllNodesWithText("Ouvrir ma cuisine locale").fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithText("Ouvrir ma cuisine locale").performScrollTo().performClick()
            ui.waitUntil(30000) {
                ui.onAllNodesWithText("Cuisine locale · sur cet appareil")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            ui.waitUntil(30000) { ui.onAllNodesWithText("Plus").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Plus").performClick()
            ui.onNodeWithText("Retrouver mon foyer PepsID").performScrollTo().performClick()
            ui.waitUntil(45000) {
                ui.onAllNodesWithText("Réessayer").fetchSemanticsNodes().isNotEmpty()
            }
            org.junit.Assert.assertEquals(account, vault.read()?.getString("id"))
        } finally {
            vault.clear()
            prefs.edit().clear().commit()
        }
    }

    @Test
    fun guestCanAddToShoppingWithoutNetwork() {
        ui.onNodeWithText("Utiliser sur cet appareil").performScrollTo().performClick()
        ui.waitUntil(30000) {
            ui.onAllNodesWithText("Cuisine locale · sur cet appareil")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        ui.waitUntil(30000) { ui.onAllNodesWithText("Courses").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Courses").performClick()
        val name = "Citron test"
        ui.onNodeWithText("Article").performScrollTo().performTextInput(name)
        ui.onNodeWithText("Ajouter à la liste").performScrollTo().performClick()
        ui.waitUntil(30000) {
            ui.onAllNodesWithText("$name · 1 pièce").fetchSemanticsNodes().isNotEmpty()
        }
        ui.activityRule.scenario.recreate()
        ui.waitUntil(30000) { ui.onAllNodesWithText("Courses").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Courses").performClick()
        ui.onNodeWithText("$name · 1 pièce").assertExists()
    }
}
