package com.example.campsitelotterysystem.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.controller.UserController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.User
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Purpose : Administrator area (US 03.01.01, 03.02.01, 03.04.01, 03.05.01, 03.06.01, 03.07.01,
 *           03.08.01, 03.11.01, 03.12.01), matching the storyboard.
 * Role : A slide-out "Menu" (US 03.11.01) switches between Dashboard, Media Moderation and
 *        Audit & Logs. The dashboard shows counts, a "Campsites | Profiles & Owners" toggle,
 *        and remove / delete / ban buttons with confirmation pop-ups.
 * Outstanding issues : The "Active lotteries" count needs a lottery query for every lottery.
 *        "Ban / Remove Owner" uses removeProfile, so a banned owner could register again
 *        with the same device. The storyboard's "Switch role" section is not built here.
 */
class AdminDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CampsiteLotterySystemTheme {
                // AdminMenuActivity can open a specific screen with START_SCREEN ("DASHBOARD", "LOGS", ...).
                AdminHome(startScreen = intent.getStringExtra("START_SCREEN"))
            }
        }
    }
}

private enum class AdminScreen(val label: String) {
    DASHBOARD("Dashboard"),
    MEDIA("Media Moderation"),
    LOGS("Audit & Logs")
}

/**
 * Holds the admin side menu and shows the screen picked in it.
 * @param startScreen optional START_SCREEN value: "DASHBOARD", "LOGS", or "MEDIA" / "IMAGES" / "GALLERY"
 */
@Composable
fun AdminHome(startScreen: String? = null) {
    var current by remember {
        mutableStateOf(
            when (startScreen?.uppercase()) {
                "LOGS" -> AdminScreen.LOGS
                "MEDIA", "IMAGES", "GALLERY" -> AdminScreen.MEDIA
                else -> AdminScreen.DASHBOARD
            }
        )
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerContent(
                sectionLabel = "Admin tools",
                items = AdminScreen.values().map { screen ->
                    DrawerItem(
                        label = screen.label,
                        selected = screen == current,
                        onClick = {
                            current = screen
                            scope.launch { drawerState.close() }
                        }
                    )
                }
            )
        }
    ) {
        when (current) {
            AdminScreen.DASHBOARD -> AdminDashboardScreen(onMenu = openMenu)
            AdminScreen.MEDIA -> ImageGalleryScreen(onMenu = openMenu)
            AdminScreen.LOGS -> AdminLogsScreen(onMenu = openMenu)
        }
    }
}

/**
 * "Admin Dashboard": counts, the Campsites | Profiles & Owners toggle, and the list for that tab.
 * Campsites and profiles are loaded here once so the count tiles and the lists stay in step.
 */
@Composable
fun AdminDashboardScreen(modifier: Modifier = Modifier, onMenu: (() -> Unit)? = null) {
    val userDB = remember { FirestoreUserDB() }
    val campsiteDB = remember { FirestoreCampsiteDB() }
    val lotteryDB = remember { FirestoreLotteryDB() }
    val campsiteController = remember { CampsiteController(campsiteDB) }
    val lotteryController = remember { LotteryController(lotteryDB, userDB) }
    val userController = remember { UserController(userDB, campsiteDB, lotteryDB, lotteryController, campsiteController) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun toast(text: String) { scope.launch { snackbarHostState.showSnackbar(text) } }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var users by remember { mutableStateOf<List<User>>(emptyList()) }
    var campsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshTrigger) {
        userController.getAllProfiles(
            onSuccess = { users = it },
            onFailure = { error -> toast("Failed to load profiles: ${error.message}") }
        )
        campsiteController.getAllCampsites(
            onSuccess = { campsites = it },
            onFailure = { error -> toast("Failed to load campsites: ${error.message}") }
        )
    }

    Box(modifier.fillMaxSize()) {
        AppPage(
            title = "Admin Dashboard",
            subtitle = "Moderate campsites, users, and owners",
            onMenu = onMenu
        ) {
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("%,d".format(campsites.size), "Campsites", Modifier.weight(1f))
                    StatTile("%,d".format(users.size), "Profiles", Modifier.weight(1f))
                    StatTile("%,d".format(users.count { isOwner(it) }), "Owners", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                PillTabs(listOf("Campsites", "Profiles & Owners"), selectedTabIndex, { selectedTabIndex = it })
                Spacer(Modifier.height(12.dp))
            }
            when (selectedTabIndex) {
                0 -> AdminCampsitesTab(campsites, campsiteController, onChanged = { refreshTrigger++ }, toast = { toast(it) })
                else -> AdminProfilesTab(users, userController, onChanged = { refreshTrigger++ }, toast = { toast(it) })
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

private fun isOwner(user: User) = user.role.contains("owner", ignoreCase = true)

private fun roleLabel(user: User): String = when {
    isOwner(user) -> "Campsite owner"
    user.role.contains("admin", ignoreCase = true) -> "Administrator"
    user.role.isBlank() -> "Entrant"
    else -> user.role.replaceFirstChar { it.uppercase() }
}

// ------------------------------------------------------------------------------------
//                                   PROFILES TAB
// ------------------------------------------------------------------------------------

/** "Profiles & Owners" tab (US 03.02.01, 03.05.01, 03.07.01). */
@Composable
fun AdminProfilesTab(
    users: List<User>,
    userController: UserController,
    onChanged: () -> Unit,
    toast: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var userToDelete by remember { mutableStateOf<User?>(null) }
    var ownerToBan by remember { mutableStateOf<User?>(null) }
    var selectedUser by remember { mutableStateOf<User?>(null) }

    val query = searchQuery.trim()
    val filteredUsers = users.filter { user ->
        query.isBlank() ||
                user.name.orEmpty().contains(query, ignoreCase = true) ||
                user.deviceId.orEmpty().contains(query, ignoreCase = true)
    }

    fun remove(user: User, successText: String) {
        userController.removeProfile(
            user = user,
            onSuccess = { onChanged(); toast(successText) },
            onFailure = { error -> toast("Delete failed: ${error.message}") }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AppTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search profiles",
                placeholder = "Name or device ID",
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filteredUsers.isEmpty()) {
            item {
                Text(
                    if (users.isEmpty()) "No profiles found." else "No matching profiles.",
                    color = MutedText
                )
            }
        }
        items(filteredUsers) { user ->
            AppCard(Modifier.fillMaxWidth(), onClick = { selectedUser = user }) {
                Text(user.name.ifBlank { "Unnamed User" }, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${roleLabel(user)} · ${user.deviceId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText
                )
                Spacer(Modifier.height(10.dp))
                if (isOwner(user)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DangerButton("Delete Profile", { userToDelete = user }, Modifier.weight(1f))
                        DangerButton("Ban / Remove Owner", { ownerToBan = user }, Modifier.weight(1f))
                    }
                } else {
                    DangerButton("Delete Profile", { userToDelete = user }, Modifier.fillMaxWidth())
                }
            }
        }
    }

    selectedUser?.let { user ->
        AlertDialog(
            onDismissRequest = { selectedUser = null },
            containerColor = CardSurface,
            title = { Text("Profile Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InfoRow("Name", user.name.ifBlank { "—" })
                    InfoRow("Role", roleLabel(user))
                    InfoRow("Device ID", user.deviceId)
                    InfoRow("Email", user.email.orEmpty().ifBlank { "—" })
                    InfoRow("Phone", user.phoneNumber.orEmpty().ifBlank { "—" })
                }
            },
            confirmButton = { TextButton(onClick = { selectedUser = null }) { Text("Close", color = BrandOrangeDark) } }
        )
    }

    userToDelete?.let { user ->
        ConfirmDangerDialog(
            title = "Delete Profile?",
            text = "${user.name.ifBlank { "This user" }} will be permanently removed, taken off all waitlists, and any campsites they own will be removed.",
            confirmLabel = "Delete Profile",
            onConfirm = { userToDelete = null; remove(user, "Profile successfully deleted") },
            onDismiss = { userToDelete = null }
        )
    }

    ownerToBan?.let { owner ->
        ConfirmDangerDialog(
            title = "Ban / Remove Owner?",
            text = "${owner.name.ifBlank { "This owner" }} will lose owner access for violating app policy, and their campsites will be removed.",
            confirmLabel = "Ban Owner",
            onConfirm = { ownerToBan = null; remove(owner, "Owner removed") },
            onDismiss = { ownerToBan = null }
        )
    }
}

// ------------------------------------------------------------------------------------
//                                   CAMPSITES TAB
// ------------------------------------------------------------------------------------

/** "Campsites" tab (US 03.01.01, 03.04.01). */
@Composable
fun AdminCampsitesTab(
    campsites: List<Campsite>,
    campsiteController: CampsiteController,
    onChanged: () -> Unit,
    toast: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCampsite by remember { mutableStateOf<Campsite?>(null) }
    var campsiteToDelete by remember { mutableStateOf<Campsite?>(null) }

    val query = searchQuery.trim()
    val filtered = campsites.filter {
        query.isBlank() ||
                it.name.contains(query, ignoreCase = true) ||
                it.location.contains(query, ignoreCase = true) ||
                it.ownerId.contains(query, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AppTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search campsites",
                placeholder = "Name, location or owner ID",
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filtered.isEmpty()) {
            item {
                Text(
                    if (campsites.isEmpty()) "No campsites are currently registered in the system." else "No matching campsites.",
                    color = MutedText
                )
            }
        }
        items(filtered) { campsite ->
            AppCard(Modifier.fillMaxWidth(), onClick = { selectedCampsite = campsite }) {
                Text(campsite.name.ifBlank { "Unnamed Campsite" }, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${campsite.location} · Owner: ${campsite.ownerId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText
                )
                Spacer(Modifier.height(10.dp))
                DangerButton("Remove Campsite", { campsiteToDelete = campsite }, Modifier.fillMaxWidth())
            }
        }
    }

    selectedCampsite?.let { c ->
        AlertDialog(
            onDismissRequest = { selectedCampsite = null },
            containerColor = CardSurface,
            title = { Text(c.name.ifBlank { "Campsite Details" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InfoRow("Location", c.location)
                    InfoRow("Max occupancy", c.maximumOccupancy.toString())
                    InfoRow("Price", "$${c.pricePerNight}/night")
                    InfoRow("Owner ID", c.ownerId)
                }
            },
            confirmButton = { TextButton(onClick = { selectedCampsite = null }) { Text("Close", color = BrandOrangeDark) } }
        )
    }

    campsiteToDelete?.let { campsite ->
        ConfirmDangerDialog(
            title = "Remove Campsite?",
            text = "${campsite.name.ifBlank { "This campsite" }} will be removed from the app and its active lotteries will be cancelled.",
            confirmLabel = "Remove Campsite",
            onConfirm = {
                campsiteToDelete = null
                if (campsite.id.isNotBlank()) {
                    campsiteController.removeCampsite(
                        campsite = campsite,
                        onSuccess = { onChanged(); toast("Campsite successfully deleted") },
                        onFailure = { error -> toast("Delete failed: ${error.message}") }
                    )
                }
            },
            onDismiss = { campsiteToDelete = null }
        )
    }
}

/** White pop-up with "Cancel" and a salmon confirm button, as in the storyboard. */
@Composable
fun ConfirmDangerDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    busy: Boolean = false
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = CardSurface,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = MutedText) },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !busy) { Text("Cancel", color = Charcoal) }
        },
        confirmButton = { DangerButton(if (busy) "Working..." else confirmLabel, onConfirm, enabled = !busy) }
    )
}
