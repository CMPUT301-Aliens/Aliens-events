package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.campsitelotterysystem.ui.QRCodeScreen
import org.junit.Rule
import org.junit.Test

class QRCodeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ScreenOpensWithTitleAndMessage() {
        composeRule.setContent {
            MaterialTheme {QRCodeScreen(campsiteId = null , onBack = {})}
            }
        composeRule.onNodeWithText("Share Campsite").assertIsDisplayed()
        composeRule.onNodeWithText("No campsite was given.").assertIsDisplayed()
        }
}