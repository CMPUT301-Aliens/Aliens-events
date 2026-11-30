package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.campsitelotterysystem.db.CampsiteDB
import com.example.campsitelotterysystem.db.LotteryDB
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.model.User
import com.example.campsitelotterysystem.ui.WelcomeScreen
import org.junit.Assert
import org.junit.Rule
import org.junit.Test

/**
 * Purpose : UI tests for WelcomeScreen (US 01.09.01, US 03.11.01, US 01.11.01)
 * Role : Verifies automatic Device ID sign-in, role selection (Entrant, Campsite Owner,
 *        Administrator), error handling when sign-in or role updates fail, and policy navigation.
 * Outstanding issues : none
 */
class WelcomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeUserDB(
        var failSignIn: Boolean = false,
        var failRoleUpdate: Boolean = false,
        var holdSignInResponse: Boolean = false,
        var initialRole: String = "entrant"
    ) : UserDB {
        var signedInDeviceId: String? = null
        val updatedUsers = mutableListOf<User>()
        private var pendingSignInSuccess: ((User) -> Unit)? = null

        override fun getOrCreateUser(
            deviceId: String,
            onSuccess: (User) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            signedInDeviceId = deviceId
            if (holdSignInResponse) {
                pendingSignInSuccess = onSuccess
                return
            }
            if (failSignIn) {
                onFailure(Exception("Simulated sign-in failure"))
            } else {
                onSuccess(User(deviceId = deviceId, role = initialRole))
            }
        }

        fun completeHeldSignIn() {
            val id = signedInDeviceId ?: "test-device-1"
            pendingSignInSuccess?.invoke(User(deviceId = id, role = "entrant"))
            pendingSignInSuccess = null
        }

        override fun updateProfile(
            user: User,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            if (failRoleUpdate) {
                onFailure(Exception("Simulated role update failure"))
            } else {
                updatedUsers.add(user)
                onSuccess()
            }
        }

        override fun getUserById(userId: String, onSuccess: (User?) -> Unit, onFailure: (Exception) -> Unit) {}
        override fun setNotificationPreference(userId: String, enabled: Boolean, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteProfile(userId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteOwnerProfile(
            ownerId: String,
            campsiteDB: CampsiteDB,
            lotteryDB: LotteryDB,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) {}
        override fun getAllUsers(onSuccess: (List<User>) -> Unit, onFailure: (Exception) -> Unit) {}
    }

    @Test
    fun autoSignInDisplaysBrandingAndEnablesRoleButtons() {
        val fakeDB = FakeUserDB()

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = {},
                    onSelectOwner = {},
                    onSelectAdmin = {},
                    onOpenPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("Alberta Campsite Lottery", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Signed in automatically with Device ID").assertIsDisplayed()
        composeRule.onNodeWithText("What kind of user are you?").assertIsDisplayed()

        composeRule.onNodeWithText("Entrant").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Campsite Owner").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Administrator").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("App Policy & Guidelines").assertIsDisplayed().assertIsEnabled()

        Assert.assertTrue(!fakeDB.signedInDeviceId.isNullOrBlank())
    }

    @Test
    fun roleButtonsStayDisabledWhileSigningIn() {
        val fakeDB = FakeUserDB(holdSignInResponse = true)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    deviceId = "test-device-1",
                    onSelectEntrant = {},
                    onSelectOwner = {},
                    onSelectAdmin = {},
                    onOpenPolicy = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithText("Signing in automatically with Device ID...").assertIsDisplayed()
        composeRule.onNodeWithText("Entrant").assertIsNotEnabled()
        composeRule.onNodeWithText("Campsite Owner").assertIsNotEnabled()
        composeRule.onNodeWithText("Administrator").assertIsNotEnabled()

        // Finish sign-in and re-enable clock so CircularProgressIndicator stops before Activity teardown
        composeRule.runOnUiThread {
            fakeDB.completeHeldSignIn()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    @Test
    fun failedSignInShowsErrorAndKeepsRoleButtonsDisabled() {
        val fakeDB = FakeUserDB(failSignIn = true)

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = {},
                    onSelectOwner = {},
                    onSelectAdmin = {},
                    onOpenPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("Check your connection.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Entrant").assertIsNotEnabled()
        composeRule.onNodeWithText("Campsite Owner").assertIsNotEnabled()
        composeRule.onNodeWithText("Administrator").assertIsNotEnabled()
    }

    @Test
    fun selectingEntrantUpdatesRoleAndCallsCallback() {
        val fakeDB = FakeUserDB()
        var selectedUser: User? = null

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = { selectedUser = it },
                    onSelectOwner = {},
                    onSelectAdmin = {},
                    onOpenPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("Entrant").performClick()

        composeRule.runOnIdle {
            Assert.assertEquals("entrant", selectedUser?.role)
            Assert.assertEquals("entrant", fakeDB.updatedUsers.lastOrNull()?.role)
        }
    }

    @Test
    fun selectingOwnerUpdatesRoleAndCallsCallback() {
        val fakeDB = FakeUserDB()
        var selectedUser: User? = null

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = {},
                    onSelectOwner = { selectedUser = it },
                    onSelectAdmin = {},
                    onOpenPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("Campsite Owner").performClick()

        composeRule.runOnIdle {
            Assert.assertEquals("owner", selectedUser?.role)
            Assert.assertEquals("owner", fakeDB.updatedUsers.lastOrNull()?.role)
        }
    }

    @Test
    fun selectingAdminUpdatesRoleAndCallsCallback() {
        val fakeDB = FakeUserDB()
        var selectedUser: User? = null

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = {},
                    onSelectOwner = {},
                    onSelectAdmin = { selectedUser = it },
                    onOpenPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("Administrator").performClick()

        composeRule.runOnIdle {
            Assert.assertEquals("admin", selectedUser?.role)
            Assert.assertEquals("admin", fakeDB.updatedUsers.lastOrNull()?.role)
        }
    }

    @Test
    fun failedRoleUpdateShowsErrorAndDoesNotNavigate() {
        val fakeDB = FakeUserDB(failRoleUpdate = true)
        var navigatedUser: User? = null

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = { navigatedUser = it },
                    onSelectOwner = { navigatedUser = it },
                    onSelectAdmin = { navigatedUser = it },
                    onOpenPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("Campsite Owner").performClick()

        composeRule.onNodeWithText("Please try again.", substring = true).assertIsDisplayed()
        composeRule.runOnIdle {
            Assert.assertNull(navigatedUser)
            Assert.assertFalse(fakeDB.updatedUsers.any { it.role == "owner" })
        }
    }

    @Test
    fun policyButtonTriggersOnOpenPolicy() {
        val fakeDB = FakeUserDB()
        var policyOpened = false

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = {},
                    onSelectOwner = {},
                    onSelectAdmin = {},
                    onOpenPolicy = { policyOpened = true }
                )
            }
        }

        composeRule.onNodeWithText("App Policy & Guidelines").performClick()

        composeRule.runOnIdle {
            Assert.assertTrue(policyOpened)
        }
    }

    @Test
    fun adminRoleIsPreservedWhenSelectingOtherRoles() {
        val fakeDB = FakeUserDB(initialRole = "admin")
        var selectedUser: User? = null

        composeRule.setContent {
            MaterialTheme {
                WelcomeScreen(
                    userDB = fakeDB,
                    onSelectEntrant = { selectedUser = it },
                    onSelectOwner = {},
                    onSelectAdmin = {},
                    onOpenPolicy = {}
                )
            }
        }

        composeRule.onNodeWithText("Entrant").performClick()

        composeRule.runOnIdle {
            Assert.assertEquals("admin", selectedUser?.role)
            Assert.assertEquals("admin", fakeDB.updatedUsers.lastOrNull()?.role)
        }
    }
}