package com.example.campsitelotterysystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.campsitelotterysystem.ui.LotteryEditScreen
import com.example.campsitelotterysystem.ui.LotteryManagementScreen
import org.junit.Rule
import org.junit.Test

/**
 * UI tests for the lottery screens (#17, #32, #41, #34).
 * They open the screens with no campsite, so they don't need any Firestore data.
 * Updated for the restyled form (Registration / Booking Available Period / Lottery Settings cards),
 * with help from AI - Claude - 2026-11-30.
 */
class LotteryScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun publishIsDisabledWhenFormIsEmpty() {
        composeRule.setContent { LotteryEditScreen(campsiteId = null) }

        composeRule.onNodeWithText("Publish Lottery Listing").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun formShowsAllFields() {
        composeRule.setContent { LotteryEditScreen(campsiteId = null) }

        composeRule.onNodeWithText("Registration Start").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Registration End").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Booking Start").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Booking End").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Winners to Draw").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Capacity (optional)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun winnersAloneDoesNotEnablePublish() {
        composeRule.setContent { LotteryEditScreen(campsiteId = null) }

        composeRule.onNodeWithText("Winners to Draw").performScrollTo().performTextInput("3")

        composeRule.onNodeWithText("Publish Lottery Listing").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun managementScreenWithoutCampsiteShowsMessage() {
        composeRule.setContent { LotteryManagementScreen(campsiteId = null) }

        composeRule.onNodeWithText("Waitlist & Winner Management").assertIsDisplayed()
        composeRule.onNodeWithText("No campsite was given.").assertIsDisplayed()
    }
}
