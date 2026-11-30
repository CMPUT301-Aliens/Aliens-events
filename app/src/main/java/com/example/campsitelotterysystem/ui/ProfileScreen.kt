package com.example.campsitelotterysystem.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.User
import java.io.File

/**
 * Purpose: Entrant profile and settings screen.
 *
 * Allows the entrant to:
 * - Select and locally save a profile image.
 * - Edit name, email and phone number.
 * - View the device ID.
 * - Manage notification preferences.
 * - Delete their profile.
 *
 * Profile images are stored in the application's private storage.
 */
@Composable
fun ProfileScreen(
    userDB: UserDB = remember { FirestoreUserDB() },
    onDeleted: () -> Unit = {},
    onOpenSearch: () -> Unit = {}
) {
    val context = LocalContext.current
    val userId = remember { getCurrentUserId(context) }

    var menuExpanded by remember { mutableStateOf(false) }
    var user by remember { mutableStateOf<User?>(null) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Display messages on the screen.
    fun show(text: String, error: Boolean) {
        message = text
        messageIsError = error
    }

    // Load the previously saved profile image.
    var profileImageFile by remember {
        mutableStateOf(
            File(context.filesDir, "profile_image.jpg")
                .takeIf { it.exists() && it.length() > 0 }
        )
    }

    // Select an image from the device.
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->

        uri?.let { selectedUri ->
            try {
                val savedFile = File(
                    context.filesDir,
                    "profile_image.jpg"
                )

                val inputStream =
                    context.contentResolver.openInputStream(selectedUri)

                if (inputStream != null) {
                    inputStream.use { input ->
                        savedFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }

                    if (savedFile.exists() && savedFile.length() > 0) {
                        profileImageFile = savedFile
                        show("Profile image updated.", false)
                    } else {
                        show("Could not save the selected image.", true)
                    }
                } else {
                    show("Could not open the selected image.", true)
                }

            } catch (e: Exception) {
                show("Could not save the selected image.", true)
            }
        }
    }

    // Load the user's profile from the database.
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
            onFailure = {
                show(
                    "Could not load your profile. Check your connection.",
                    true
                )
            }
        )
    }

    LaunchedEffect(userId) {
        loadProfile()
    }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(
                            horizontal = 4.dp,
                            vertical = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true }
                        ) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = "Open menu"
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = {
                                menuExpanded = false
                            }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text("Explore / Search")
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenSearch()
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Waitlists") },
                                onClick = {
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Bookings") },
                                onClick = {
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Profile") },
                                onClick = {
                                    menuExpanded = false
                                }
                            )
                        }
                    }

                    Column {
                        Text(
                            "Your Profile & Settings",
                            style = MaterialTheme.typography.titleLarge
                        )

                        Text(
                            "Manage your account and preferences",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Profile Image
            ProfileCard("Profile Image") {

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        val bitmap = remember(profileImageFile) {
                            profileImageFile?.let { file ->
                                if (file.exists()) {
                                    BitmapFactory.decodeFile(
                                        file.absolutePath
                                    )
                                } else {
                                    null
                                }
                            }
                        }

                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Profile image",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text("No image")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            imagePicker.launch("image/*")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Upload / Change Image")
                    }
                }
            }

            // Personal Information
            ProfileCard("Personal Information") {

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                message?.let {
                    Text(
                        text = it,
                        color = if (messageIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }

                Button(
                    enabled = user != null,
                    onClick = {

                        val problem = validateProfile(
                            name,
                            email,
                            phone
                        )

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
                                onSuccess = {
                                    user = updated
                                    show("Profile saved.", false)
                                },
                                onFailure = {
                                    show(
                                        "Could not save your profile.",
                                        true
                                    )
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Changes")
                }
            }

            // Device ID
            ProfileCard("Device ID · Read-only") {

                OutlinedTextField(
                    value = userId,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Preferences
            ProfileCard("Preferences") {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Text("Receive Push Notifications")

                    Switch(
                        checked = notificationsEnabled,
                        enabled = user != null,
                        onCheckedChange = { enabled ->

                            notificationsEnabled = enabled

                            userDB.setNotificationPreference(
                                userId,
                                enabled,
                                onSuccess = {
                                    show(
                                        "Notification preference saved.",
                                        false
                                    )
                                },
                                onFailure = {
                                    notificationsEnabled = !enabled
                                    show(
                                        "Could not save notification preference.",
                                        true
                                    )
                                }
                            )
                        }
                    )
                }
            }

            // Danger Zone
            ProfileCard("Danger Zone") {

                Button(
                    enabled = user != null,
                    onClick = {
                        showDeleteDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Delete Profile")
                }
            }
        }
    }

    // Delete Profile Confirmation
    if (showDeleteDialog) {

        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
            },
            title = {
                Text("Delete Profile?")
            },
            text = {
                Text(
                    "Are you sure you want to delete your profile?"
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {

                        showDeleteDialog = false

                        userDB.deleteProfile(
                            userId,
                            onSuccess = {

                                user = null
                                name = ""
                                email = ""
                                phone = ""
                                notificationsEnabled = true

                                onDeleted()
                                loadProfile()

                                show("Profile deleted.", false)
                            },
                            onFailure = {
                                show(
                                    "Could not delete your profile.",
                                    true
                                )
                            }
                        )
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete Profile")
                }
            }
        )
    }
}

/**
 * Keeps a consistent layout for profile cards.
 */
@Composable
private fun ProfileCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall
            )

            content()
        }
    }
}

/**
 * Email validation pattern.
 */
private val EMAIL_REGEX =
    Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/**
 * Returns an error message for invalid profile input,
 * or null if the input is valid.
 */
internal fun validateProfile(
    name: String,
    email: String,
    phone: String
): String? = when {

    name.isBlank() ->
        "Name is required."

    email.isNotBlank() &&
            !EMAIL_REGEX.matches(email.trim()) ->
        "Email is not valid."

    phone.isNotBlank() &&
            phone.count { it.isDigit() } < 10 ->
        "Phone number needs at least 10 digits."

    else -> null
}