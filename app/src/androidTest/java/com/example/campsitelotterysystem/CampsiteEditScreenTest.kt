package com.example.campsitelotterysystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.CampsiteDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.ui.CampsiteEditScreen
import junit.framework.TestCase.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Purpose : UI tests for register , view and edit.
 * Role : checks types and taps like a real owner from dummy data
 * Outstanding issues : none
 * Updated for the restyled two-step form (Step 1 details, Step 2 location / photos / policies),
 * with help from AI - Claude - 2026-11-30.
 */

class CampsiteEditScreenTest {
    @get:Rule
    val draw = createComposeRule()

    private class DummyCampsiteDB : CampsiteDB {
        val savedData = mutableListOf<Campsite>()

        override fun addCampsite(
            campsite: Campsite, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit
        ) {
            val id = "fake-id-${savedData.size + 1}"
            savedData.add(campsite.copy(id = id))
            onSuccess(id)
        }

        override fun updateCampsite(
            campsite: Campsite, onSuccess: () -> Unit, onFailure: (Exception) -> Unit
        ) {
            val index = savedData.indexOfFirst { it.id == campsite.id }
            if (index >= 0) {
                savedData[index] = campsite
            }
            onSuccess()
        }

        override fun getCampsitesByOwner(
            ownerId: String,
            onSuccess: (List<Campsite>) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            onSuccess(savedData.filter { it.ownerId == ownerId })
        }

        override fun getCampsite(
            id: String,
            onSuccess: (Campsite?) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            onSuccess(savedData.firstOrNull { it.id == id })
        }

        override fun getAllCampsites(
            onSuccess: (List<Campsite>) -> Unit, onFailure: (Exception) -> Unit
        ) {
            onSuccess(savedData)
        }

        override fun removeCampsite(
            campsite: Campsite, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit
        ) {
            onSuccess(campsite.id)
        }

        override fun removeAllCampsitesByOwner(
            ownerId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit
        ) {
            onSuccess()
        }
    }

    private val existing = Campsite(
        id = "c1",
        ownerId = "owner-1",
        name = "Lakeview",
        location = "Banff",
        maximumOccupancy = 4,
        pricePerNight = 65.0,
        tags = listOf("lake", "hiking")
    )

    private fun type(label: String, text: String) = draw.onNodeWithText(label).performScrollTo().performTextInput(text)

    private fun tap(buttonText: String) = draw.onNodeWithText(buttonText).performScrollTo().performClick()

    @Test
    fun emptyFormShowsError() {
        val db = DummyCampsiteDB()
        draw.setContent { CampsiteEditScreen(CampsiteController(db), "owner-1", null, onDone = {}) }
        tap("Continue to Step 2")
        tap("Publish Campsite")

        draw.onNodeWithText("Campsite name cannot be blank.", substring = true).assertExists()
        assertEquals(0, db.savedData.size)
    }

    @Test
    fun FilledFormSavesCampsite() {
        val db = DummyCampsiteDB()
        draw.setContent { CampsiteEditScreen(CampsiteController(db), "owner-1", null, onDone = {}) }
        // Step 1: campsite details
        type("Campsite Name", "Lakeview")
        type("Maximum Occupancy", "4")
        type("Category / Tags", "lake, hiking")
        tap("Continue to Step 2")
        // Step 2: location, then publish
        type("Location", "Banff")
        tap("Publish Campsite")

        draw.runOnIdle {
            assertEquals(1, db.savedData.size)
            assertEquals("owner-1", db.savedData[0].ownerId)
        }
    }

    @Test
    fun existingCampsiteShowsDetails() {
        val db = DummyCampsiteDB()
        db.savedData.add(existing)
        draw.setContent { CampsiteEditScreen(CampsiteController(db), "owner-1", "c1", onDone = {}) }

        draw.onNodeWithText("Campsite Details").assertIsDisplayed()
        draw.onNodeWithText("Lakeview").performScrollTo().assertIsDisplayed()
        draw.onNodeWithText("Edit Campsite").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun editButtonUnlocksPrefilledForm() {
        val db = DummyCampsiteDB()
        db.savedData.add(existing)
        draw.setContent { CampsiteEditScreen(CampsiteController(db), "owner-1", "c1", onDone = {}) }

        tap("Edit Campsite")
        tap("Continue to Step 2")
        draw.onNodeWithText("Update Campsite Details").performScrollTo().assertIsDisplayed()
        draw.onNodeWithText("Cancel").performScrollTo().assertIsDisplayed()
    }
}
