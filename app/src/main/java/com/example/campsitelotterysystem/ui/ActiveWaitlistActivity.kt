package com.example.campsitelotterysystem.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.ui.components.AppCard
import com.example.campsitelotterysystem.ui.components.AppDrawerContent
import com.example.campsitelotterysystem.ui.components.AppPage
import com.example.campsitelotterysystem.ui.components.DrawerItem
import com.example.campsitelotterysystem.ui.components.DangerOutlineButton
import com.example.campsitelotterysystem.ui.components.OutlineOrangeButton
import com.example.campsitelotterysystem.ui.components.PrimaryButton
import com.example.campsitelotterysystem.ui.components.StatusChip
import com.example.campsitelotterysystem.ui.components.SuccessButton
import com.example.campsitelotterysystem.ui.theme.BlockedGrey
import com.example.campsitelotterysystem.ui.theme.Charcoal
import com.example.campsitelotterysystem.ui.theme.DangerRed
import com.example.campsitelotterysystem.ui.theme.DangerRedLight
import com.example.campsitelotterysystem.ui.theme.MutedText
import com.example.campsitelotterysystem.ui.theme.SuccessGreen
import com.example.campsitelotterysystem.ui.theme.SuccessGreenLight
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Purpose: Displays all waitlists user is currently in, and allows them to either unenroll or book if they're the winner.
 *          (US 01.02.01 Join waitlist / US 01.02.02 Leave waitlist)
 * Authors: Screen, join/leave/book logic by Owen. Restyled to the storyboard (orange header, drawer menu,
 *          white cards, status chips, banner) and crash fixes by Edward, with help from AI - Claude - 2026-11-30.
 * Role: Allow user to interact with lotteries they're in waitlist for
 * Outstanding Issues: none known. (Leaving now asks for confirmation first.)
 */

/** Formats a lottery date as "Nov 1, 2026"; anything that isn't a Date is shown as-is. */
private fun waitlistDate(value: Any?): String = when (value) {
    is Date -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(value)
    null -> "?"
    else -> value.toString()
}

//Following function is adapted from Anthropic, Claude
//(MS PAINT DIAGRAM OF REQUESTED UI TEMPLATE)
//Have list of kotlin class i want to display in this form, where blue is an image, yellow is a button, and all other colours are text. Need to display directly under other part of composible function
//5/11/2026
@Composable
fun WaitlistRow(
    inputLottery: Lottery,
    userId: String,
    modifier: Modifier = Modifier,
    updateBanner: (String, Boolean) -> Unit,
    displayNextScreen: (Lottery) -> Unit
) {
    var lottery by remember(inputLottery) { mutableStateOf<Lottery?>(inputLottery) }
    var buttonError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val campsiteController = remember { CampsiteController() }
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }
    var primaryCampsite by remember { mutableStateOf<Campsite?>(null) }
    var campsiteLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("") }
    var confirmationPopUp by remember { mutableStateOf(false) }

    // firstOrNull: a lottery with no campsites used to crash on campsiteIds[0].
    val firstCampsiteId = inputLottery.campsiteIds.firstOrNull()
    LaunchedEffect(firstCampsiteId) {
        if (firstCampsiteId == null) {
            campsiteLoading = false
        } else {
            campsiteController.getCampsite(
                firstCampsiteId,
                onSuccess = { primaryCampsite = it; campsiteLoading = false },
                onFailure = { campsiteLoading = false }
            )
        }
    }

    /** Reloads this lottery so the status / button match the database. */
    fun refresh() {
        val id = lottery?.id ?: inputLottery.id
        lotteryController.getLotteryById(
            lotteryId = id,
            onSuccess = { updatedLottery ->
                lottery = updatedLottery
                if (updatedLottery == null) errorMessage = "Could not load lottery. Please go back."
                busy = false
            },
            onFailure = {
                errorMessage = "Could not load lottery. Please go back."
                lottery = null
                busy = false
            }
        )
    }

    AppCard(modifier.fillMaxWidth()) {
        val current = lottery
        when {
            campsiteLoading -> Text("Loading campsite…", style = MaterialTheme.typography.bodySmall, color = MutedText)

            primaryCampsite == null -> {
                Text("Campsite unavailable", style = MaterialTheme.typography.titleSmall, color = Charcoal)
                Spacer(Modifier.height(2.dp))
                Text(
                    "This campsite could not be loaded. It may have been removed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText
                )
            }

            current == null -> Text(
                errorMessage.ifBlank { "Could not load the lottery for this campsite, please try again!" },
                style = MaterialTheme.typography.bodySmall,
                color = DangerRed
            )

            else -> {
                val campsite = primaryCampsite!!

                // Top section: image + three text lines
                Row(verticalAlignment = Alignment.Top) {
                    CampsiteThumb(campsite.promotionalImages.firstOrNull(), Modifier.size(72.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = campsite.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Charcoal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = campsite.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Registration: ${waitlistDate(current.registrationStartDate)} – ${waitlistDate(current.registrationEndDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Bottom section: status chip left, button right
                val inWaitlist = userId in current.waitingList
                val won = userId in current.winners
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    when {
                        current.status == "open" && inWaitlist ->
                            StatusChip("Open · Joined", SuccessGreenLight, SuccessGreen)
                        current.status == "open" ->
                            StatusChip("Open · Not joined")
                        current.status == "drawn" && won ->
                            StatusChip("Won", SuccessGreenLight, SuccessGreen)
                        current.status == "drawn" ->
                            StatusChip("Lost", DangerRedLight, DangerRed)
                        current.status == "closed" ->
                            StatusChip("Closed", BlockedGrey, MutedText)
                        else -> StatusChip(current.status.replaceFirstChar { it.uppercase() })
                    }

                    if (!buttonError) {
                        when {
                            current.status == "open" && inWaitlist -> DangerOutlineButton(
                                text = if (busy) "Leaving…" else "Leave",
                                enabled = !busy,
                                onClick = { confirmationPopUp = true }
                            )

                            current.status == "open" -> PrimaryButton(
                                text = if (busy) "Joining…" else "Re-join",
                                enabled = !busy,
                                onClick = {
                                    //attempt to join lottery
                                    busy = true
                                    lotteryController.joinWaitingList(
                                        userId,
                                        current,
                                        onSuccess = {
                                            updateBanner("Successfully enrolled!", true)
                                            // refresh after the join finishes, not at the same time
                                            refresh()
                                        },
                                        onInvalid = { reason ->
                                            busy = false
                                            updateBanner(reason, false)
                                        },
                                        onFailure = {
                                            busy = false
                                            buttonError = true
                                            updateBanner("Enrolment failed.", false)
                                        }
                                    )
                                }
                            )

                            current.status == "drawn" && won -> SuccessButton(
                                text = "Book",
                                onClick = { displayNextScreen(current) }
                            )
                        }
                    }
                }

                if (confirmationPopUp) {
                    ConfirmDangerDialog(
                        title = "Exit waitlist?",
                        text = "Are you sure you want to exit this waiting list?",
                        confirmLabel = "Leave waitlist",
                        onDismiss = { confirmationPopUp = false },
                        onConfirm = {
                            confirmationPopUp = false
                            //attempt to leave lottery
                            busy = true
                            lotteryController.leaveWaitingList(
                                userId,
                                current,
                                onSuccess = {
                                    updateBanner("Successfully unenrolled!", true)
                                    refresh()
                                },
                                onFailure = {
                                    busy = false
                                    buttonError = true
                                    updateBanner("Unenrolment failed.", false)
                                }
                            )
                        }
                    )
                }

                if (errorMessage.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                }
            }
        }
    }
}

/** Green (success) or red (error) message under the header. */
@Composable
private fun WaitlistBanner(text: String, isGreen: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(if (isGreen) SuccessGreenLight else DangerRedLight, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (isGreen) SuccessGreen else DangerRed
        )
    }
}

@Composable
fun ActiveWaitListActivity(
    userId: String,
    onOpenSearch: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenBookings: (() -> Unit)? = null,
    onOpenNotifications: (() -> Unit)? = null
) {
    var bookingScreen by remember { mutableStateOf<Lottery?>(null) }
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }
    var bannerText by remember { mutableStateOf("") }
    var isBannerGreen by remember { mutableStateOf(true) }

    val updateBanner: (String, Boolean) -> Unit = { text, bannerIsGreen ->
        bannerText = text
        isBannerGreen = bannerIsGreen
    }

    var errorMessage by remember { mutableStateOf("") }
    var waitlists by remember { mutableStateOf<List<Lottery>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    fun closeMenu(then: () -> Unit = {}) {
        scope.launch { drawerState.close() }
        then()
    }
    BackHandler(enabled = drawerState.isOpen) { closeMenu() }

    LaunchedEffect(userId, isLoading) {
        if (!isLoading) return@LaunchedEffect
        errorMessage = ""
        lotteryController.getLotteriesWithUserInWaitlist(
            userId,
            onSuccess = { lotteries ->
                waitlists = lotteries
                isLoading = false
            },
            onFailure = {
                errorMessage = "Couldn't load your waitlists. Please try again."
                isLoading = false
            }
        )
    }

    if (bookingScreen != null) {
        BackHandler { bookingScreen = null }
        LotteryWinScreen(
            lottery = bookingScreen!!,
            onBack = { bookingScreen = null },
            onReserved = { bookingScreen = null; isLoading = true },
            onDeclined = { bookingScreen = null; isLoading = true }
        )
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerContent(
                subtitle = "Quick access to core screens",
                items = buildList {
                    add(DrawerItem("Explore / Search", { closeMenu(onOpenSearch) }))
                    add(DrawerItem("Waitlists", { closeMenu() }, selected = true))
                    if (onOpenBookings != null) add(DrawerItem("Bookings", { closeMenu(onOpenBookings) }))
                    if (onOpenNotifications != null) add(DrawerItem("Notifications", { closeMenu(onOpenNotifications) }))
                    add(DrawerItem("Profile", { closeMenu(onOpenProfile) }))
                }
            )
        }
    ) {
        AppPage(
            title = "Active Waiting Lists",
            subtitle = "Lotteries you've joined and their results",
            onMenu = { scope.launch { drawerState.open() } }
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (bannerText.isNotBlank()) {
                    item { WaitlistBanner(bannerText, isBannerGreen) }
                }

                when {
                    isLoading && waitlists.isEmpty() -> item { LoadingRow() }

                    errorMessage.isNotBlank() -> item {
                        AppCard(Modifier.fillMaxWidth()) {
                            Text(errorMessage, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            OutlineOrangeButton("Try again", { isLoading = true })
                        }
                    }

                    waitlists.isEmpty() -> item {
                        AppCard(Modifier.fillMaxWidth(), contentPadding = 20.dp) {
                            Text("No waiting lists yet", style = MaterialTheme.typography.titleMedium, color = Charcoal)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Join a campsite's lottery from its details page and it will show up here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedText
                            )
                            Spacer(Modifier.height(10.dp))
                            PrimaryButton("Explore campsites", onOpenSearch, Modifier.fillMaxWidth())
                        }
                    }

                    // index in the key: a lottery with a blank id no longer crashes the list
                    else -> itemsIndexed(waitlists, key = { index, lottery -> "$index-${lottery.id}" }) { _, item ->
                        WaitlistRow(
                            inputLottery = item,
                            userId = userId,
                            updateBanner = updateBanner,
                            displayNextScreen = { bookingScreen = it }
                        )
                    }
                }
            }
        }
    }
}
