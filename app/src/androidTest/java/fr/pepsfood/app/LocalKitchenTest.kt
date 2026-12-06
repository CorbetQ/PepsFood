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
    fun guestCanAddToShoppingWithoutNetwork() {
        ui.onNodeWithText("Utiliser sur cet appareil").performScrollTo().performClick()
        ui.waitUntil(30000) {
            ui.onAllNodesWithText("Cuisine locale · sur cet appareil")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        ui.onNodeWithText("Courses").performClick()
        val name = "Citron test"
        ui.onNodeWithText("Article").performScrollTo().performTextInput(name)
        ui.onNodeWithText("Ajouter à la liste").performScrollTo().performClick()
        ui.waitUntil(30000) {
            ui.onAllNodesWithText("$name · 1 pièce").fetchSemanticsNodes().isNotEmpty()
        }
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Courses").performClick()
        ui.onNodeWithText("$name · 1 pièce").assertExists()
    }
}
