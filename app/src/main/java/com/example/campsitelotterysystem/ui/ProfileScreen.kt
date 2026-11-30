package com.example.campsitelotterysystem.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.User
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Purpose : Entrant "Your Profile & Settings" screen, laid out to match the storyboard.
 *           Edit name, email and phone (US 01.07.03), view the device ID (US 01.09.01),
 *           toggle notifications (US 01.10.01) and delete the profile (US 01.08.01).
 * Role :    Loads the current device's user through UserDB and writes changes back.
 *           The menu button opens the same side menu as the search screen.
 * Outstanding issues : Profile image upload is shown but disabled (not built yet).
 *                      Waitlists and Bookings only show in the menu when the caller passes them.
 *                      onDeleted is a hook for the caller to leave this screen.
 */
@Composable
fun ProfileScreen(
    userDB: UserDB = remember { FirestoreUserDB() },
    onDeleted: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenWaitlists: (() -> Unit)? = null,
    onOpenBookings: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val userId = remember { getCurrentUserId(context) }
    var user by remember { mutableStateOf<User?>(null) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    fun closeMenu(then: () -> Unit = {}) {
        scope.launch { drawerState.close() }
        then()
    }
    BackHandler(enabled = drawerState.isOpen) { closeMenu() }

    fun show(text: String, error: Boolean) {
        message = text
        messageIsError = error
    }

    fun loadProfile() {
        userDB.getOrCreateUser(
            userId,
            onSuccess = {
                user = it
                name = it.name
                email = it.email
                phone = it.phoneNumber
                notificationsEnabled = it.notificationsEnabled
            },
            onFailure = { show("Could not load your profile. Check your connection.", true) }
        )
    }
    LaunchedEffect(userId) { loadProfile() }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerContent(
                subtitle = "Quick access to core screens",
                items = buildList {
                    add(DrawerItem("Explore / Search", { closeMenu(onOpenSearch) }))
                    if (onOpenWaitlists != null) add(DrawerItem("Waitlists", { closeMenu(onOpenWaitlists) }))
                    if (onOpenBookings != null) add(DrawerItem("Bookings", { closeMenu(onOpenBookings) }))
                    add(DrawerItem("Profile", { closeMenu() }, selected = true))
                }
            )
        }
    ) {
        AppPage(
            title = "Your Profile & Settings",
            subtitle = "Manage your account and preferences",
            onMenu = { scope.launch { drawerState.open() } }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Profile image (upload not built yet)
                SectionCard("Profile Image") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (name.isNotBlank()) {
                            InitialsAvatar(name, size = 52.dp, background = BrandOrangeLight)
                        } else {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(BlockedGrey))
                        }
                        OutlineOrangeButton("Upload / Change Image", {}, Modifier.weight(1f), enabled = false)
                    }
                }

                // Personal information
                SectionCard("Personal Information") {
                    AppTextField(name, { name = it }, "Name", Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    AppTextField(email, { email = it }, "Email", Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    Spacer(Modifier.height(8.dp))
                    AppTextField(phone, { phone = it }, "Phone Number", Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))

                    message?.let {
                        Spacer(Modifier.height(8.dp))
                        if (messageIsError) StatusChip(it, DangerRedLight, DangerRed)
                        else StatusChip(it, SuccessGreenLight, SuccessGreen)
                    }
                    Spacer(Modifier.height(10.dp))
                    SuccessButton(
                        "Save Changes",
                        {
                            val problem = validateProfile(name, email, phone)
                            val current = user
                            if (problem != null) {
                                show(problem, true)
                            } else if (current != null) {
                                val updated = current.copy(
                                    name = name.trim(),
                                    email = email.trim(),
                                    phoneNumber = phone.trim()
                                )
                                userDB.updateProfile(
                                    updated,
                                    onSuccess = { user = updated; show("Profile saved.", false) },
                                    onFailure = { show("Could not save your profile.", true) }
                                )
                            }
                        },
                        Modifier.fillMaxWidth(),
                        enabled = user != null
                    )
                }

                // Device ID (read-only)
                SectionCard("Device ID · Read-only") {
                    Text(
                        userId,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Charcoal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(BrandOrangeLight)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // Preferences
                SectionCard("Preferences") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Receive Push Notifications", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = notificationsEnabled,
                            enabled = user != null,
                            colors = SwitchDefaults.colors(checkedTrackColor = SuccessGreen, checkedThumbColor = Color.White),
                            onCheckedChange = { enabled ->
                                notificationsEnabled = enabled
                                userDB.setNotificationPreference(
                                    userId, enabled,
                                    onSuccess = { show("Notification preference saved.", false) },
                                    onFailure = {
                                        notificationsEnabled = !enabled // revert
                                        show("Could not save notification preference.", true)
                                    }
                                )
                            }
                        )
                    }
                }

                // Danger zone
                SectionCard("Danger Zone") {
                    DangerButton("Delete Profile", { showDeleteDialog = true }, Modifier.fillMaxWidth(), enabled = user != null)
                }
            }
        }
    }

    if (showDeleteDialog) {
        ConfirmDangerDialog(
            title = "Delete Profile?",
            text = "Are you sure you want to delete your profile?",
            confirmLabel = "Delete Profile",
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                userDB.deleteProfile(
                    userId,
                    onSuccess = {
                        // Clear the screen, then recreate a default profile for this device
                        user = null
                        name = ""
                        email = ""
                        phone = ""
                        notificationsEnabled = true
                        onDeleted()
                        loadProfile()
                        show("Profile deleted.", false)
                    },
                    onFailure = { show("Could not delete your profile.", true) }
                )
            }
        )
    }
}

/**
This function is taken from AI - claude - 2026-11-05 - "Test cases for validateprofile"
 */
private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/** Returns an error message for invalid profile input, or null if it is valid. */
internal fun validateProfile(name: String, email: String, phone: String): String? = when {
    name.isBlank() -> "Name is required."
    email.isNotBlank() && !EMAIL_REGEX.matches(email.trim()) ->
        "Email is not valid."
    phone.isNotBlank() && phone.count { it.isDigit() } < 10 ->
        "Phone number needs at least 10 digits."
    else -> null
}
