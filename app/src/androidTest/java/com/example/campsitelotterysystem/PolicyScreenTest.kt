package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.campsitelotterysystem.ui.PolicyScreen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PolicyScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun policyScreenDisplaysTitleAndSections() {
        composeRule.setContent {
            MaterialTheme {
                PolicyScreen(onBack = {})
            }
        }

        composeRule.onNodeWithText("App Policy & Guidelines").assertIsDisplayed()
        composeRule.onNodeWithText("1. Purpose of the App").assertIsDisplayed()
        composeRule.onNodeWithText("2. User Accounts and Information").assertIsDisplayed()
    }

    @Test
    fun acceptAndCloseCallsBackNavigation() {
        var backCalled = false

        composeRule.setContent {
            MaterialTheme {
                PolicyScreen(onBack = { backCalled = true })
            }
        }

        composeRule.onNodeWithText("Accept and Close").performClick()

        assertTrue(backCalled)
    }
}
