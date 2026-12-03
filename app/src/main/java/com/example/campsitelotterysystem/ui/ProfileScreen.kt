package com.example.campsitelotterysystem.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Purpose : Entrant "Your Profile & Settings" screen, laid out to match the storyboard.
 *           Pick a profile image, edit name, email and phone (US 01.07.03), view the device ID (US 01.09.01),
 *           toggle notifications (US 01.10.01) and delete the profile (US 01.08.01).
 * Role :    Loads the current device's user through UserDB and writes changes back.
 *           The menu button opens the same side menu as the search screen.
 *           The profile image is scaled down to 512 px and saved in the app's private storage
 *           (profile_image.jpg); deleting the profile also deletes the image.
 * Outstanding issues : The image is only stored on this phone, so admins cannot moderate it and
 *                      it does not show next to the entrant's reviews.
 *                      Waitlists, Bookings and Notifications only show in the menu when the caller passes them.
 *                      onDeleted is a hook for the caller to leave this screen.
 */
@Composable
fun ProfileScreen(
    userDB: UserDB = remember { FirestoreUserDB() },
    onDeleted: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenWaitlists: (() -> Unit)? = null,
    onOpenBookings: (() -> Unit)? = null,
    onOpenNotifications: (() -> Unit)? = null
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

    // Profile image: the decoded picture is kept in state so a new pick always refreshes the screen.
    var profileImage by remember { mutableStateOf<Bitmap?>(null) }
    var isSavingImage by remember { mutableStateOf(false) }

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
    LaunchedEffect(Unit) {
        profileImage = withContext(Dispatchers.IO) { loadProfileImage(context) }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            isSavingImage = true
            scope.launch {
                val saved = withContext(Dispatchers.IO) { saveProfileImage(context, uri) }
                isSavingImage = false
                if (saved != null) {
                    profileImage = saved
                    show("Profile image updated.", false)
                } else {
                    show("Could not save the selected image.", true)
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerContent(
                subtitle = "Quick access to core screens",
                items = buildList {
                    add(DrawerItem("Explore / Search", { closeMenu(onOpenSearch) }))
                    if (onOpenWaitlists != null) add(DrawerItem("Waitlists", { closeMenu(onOpenWaitlists) }))
                    if (onOpenBookings != null) add(DrawerItem("Bookings", { closeMenu(onOpenBookings) }))
                    if (onOpenNotifications != null) add(DrawerItem("Notifications", { closeMenu(onOpenNotifications) }))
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
                // Profile image
                SectionCard("Profile Image") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val image = profileImage
                        when {
                            image != null -> Image(
                                bitmap = image.asImageBitmap(),
                                contentDescription = "Profile image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                            )
                            name.isNotBlank() -> InitialsAvatar(name, size = 64.dp, background = BrandOrangeLight)
                            else -> Box(Modifier.size(64.dp).clip(CircleShape).background(BlockedGrey))
                        }
                        OutlineOrangeButton(
                            if (isSavingImage) "Saving..." else "Upload / Change Image",
                            { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            Modifier.weight(1f),
                            enabled = !isSavingImage
                        )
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
                        deleteProfileImage(context)
                        profileImage = null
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

// ------------------------------------------------------------------------------------
//                       Profile image storage (app-private, this phone only)
// ------------------------------------------------------------------------------------

private const val PROFILE_IMAGE_FILE = "profile_image.jpg"
private const val PROFILE_IMAGE_MAX_SIZE = 512

/** Reads the saved profile image, or null if there is none. Call off the main thread. */
internal fun loadProfileImage(context: Context): Bitmap? {
    val file = File(context.filesDir, PROFILE_IMAGE_FILE)
    return if (file.exists() && file.length() > 0) BitmapFactory.decodeFile(file.absolutePath) else null
}

/**
 * Scales the picked image down to at most 512 px, writes it to a temporary file and then swaps it in,
 * so a failed save never destroys the previous picture. Returns the saved image, or null on failure.
 * Call off the main thread.
 */
internal fun saveProfileImage(context: Context, uri: Uri): Bitmap? {
    return try {
        // Read only the size first, then decode at a reduced sample size to avoid running out of memory.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PROFILE_IMAGE_MAX_SIZE) sample *= 2

        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val scale = minOf(1f, PROFILE_IMAGE_MAX_SIZE.toFloat() / maxOf(decoded.width, decoded.height))
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else decoded

        val target = File(context.filesDir, PROFILE_IMAGE_FILE)
        val temp = File(context.filesDir, "$PROFILE_IMAGE_FILE.tmp")
        temp.outputStream().use { resized.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        resized
    } catch (e: Exception) {
        null
    }
}

/** Removes the saved profile image (used when the profile is deleted). */
internal fun deleteProfileImage(context: Context) {
    File(context.filesDir, PROFILE_IMAGE_FILE).delete()
}
