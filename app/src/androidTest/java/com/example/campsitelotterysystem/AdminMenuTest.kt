package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.campsitelotterysystem.ui.AdminMenuScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Purpose : UI tests for AdminMenuScreen (role switching and quick navigation).
 * Role : Verifies that menu headers, admin tools, role selection options, and navigation callbacks work as expected.
 */
class AdminMenuTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun adminMenuDisplaysHeaderAndSections() {
        composeRule.setContent {
            MaterialTheme {
                AdminMenuScreen(
                    onNavigate = {},
                    onNavigateToEntrant = {}
                )
            }
        }

        composeRule.onNodeWithText("Menu").assertIsDisplayed()
        composeRule.onNodeWithText("Quick access to your screens").assertIsDisplayed()
        composeRule.onNodeWithText("Admin tools").assertIsDisplayed()
        composeRule.onNodeWithText("Switch role").assertIsDisplayed()
    }

    @Test
    fun adminMenuDisplaysAllToolsAndRoles() {
        composeRule.setContent {
            MaterialTheme {
                AdminMenuScreen(
                    onNavigate = {},
                    onNavigateToEntrant = {}
                )
            }
        }

        composeRule.onNodeWithText("Dashboard").assertIsDisplayed()
        composeRule.onNodeWithText("Media Moderation").assertIsDisplayed()
        composeRule.onNodeWithText("Audit & Logs").assertIsDisplayed()
        composeRule.onNodeWithText("Admin").assertIsDisplayed()
        composeRule.onNodeWithText("Campsite Owner").assertIsDisplayed()
        composeRule.onNodeWithText("Entrant").assertIsDisplayed()
    }

    @Test
    fun adminMenuEntrantSelectionTriggersCallback() {
        var entrantClicked = false

        composeRule.setContent {
            MaterialTheme {
                AdminMenuScreen(
                    onNavigate = {},
                    onNavigateToEntrant = { entrantClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Entrant").performClick()
        assertTrue(entrantClicked)
    }

    @Test
    fun adminMenuOwnerSelectionTriggersNavigation() {
        var navigateClicked = false

        composeRule.setContent {
            MaterialTheme {
                AdminMenuScreen(
                    onNavigate = { navigateClicked = true },
                    onNavigateToEntrant = {}
                )
            }
        }

        composeRule.onNodeWithText("Campsite Owner").performClick()
        assertTrue(navigateClicked)
    }
}
