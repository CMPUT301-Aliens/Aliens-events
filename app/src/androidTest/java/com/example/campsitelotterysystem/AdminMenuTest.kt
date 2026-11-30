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
 * Outstanding issues : none
 */
class AdminMenuTest {

    @get:Rule
    val composeRule = createComposeRule()

    /**
     * Verifies that the top header banner and section titles are displayed on the Admin Menu screen.
     */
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

        // Verify header and section title nodes exist and are displayed
        composeRule.onNodeWithText("Menu").assertIsDisplayed()
        composeRule.onNodeWithText("Quick access to your screens").assertIsDisplayed()
        composeRule.onNodeWithText("Admin tools").assertIsDisplayed()
        composeRule.onNodeWithText("Switch role").assertIsDisplayed()
    }

    /**
     * Verifies that all admin tools (Dashboard, Media Moderation, Audit & Logs) and roles (Admin, Campsite Owner, Entrant) options are rendered.
     */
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

        // Verify tool items
        composeRule.onNodeWithText("Dashboard").assertIsDisplayed()
        composeRule.onNodeWithText("Media Moderation").assertIsDisplayed()
        composeRule.onNodeWithText("Audit & Logs").assertIsDisplayed()

        // Verify role selection items
        composeRule.onNodeWithText("Admin").assertIsDisplayed()
        composeRule.onNodeWithText("Campsite Owner").assertIsDisplayed()
        composeRule.onNodeWithText("Entrant").assertIsDisplayed()
    }

    /**
     * Verifies that tapping the "Entrant" option triggers the callback to navigate back to the entrant home screen.
     */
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

        // Click the Entrant role option and verify callback execution
        composeRule.onNodeWithText("Entrant").performClick()
        assertTrue(entrantClicked)
    }

    /**
     * Verifies that tapping an owner tool option ("Campsite Owner") triggers the navigation callback.
     */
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

        // Click the Campsite Owner role option and verify callback execution
        composeRule.onNodeWithText("Campsite Owner").performClick()
        assertTrue(navigateClicked)
    }
}
