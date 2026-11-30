package com.example.campsitelotterysystem.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Purpose: The owner's "Lottery & Waitlist" screen for creating, viewing, and editing a lottery
 * (US 02.04.01 - 02.04.07; #15, #17, #32, #16, #33, #34, #18, #111).
 * Role: Opened by the Manage Lottery button with EXTRA_CAMPSITE_ID. The owner can add more of their
 * campsites, or other owners' campsites to make a pooled lottery (#111), and edit it until registration ends.
 * Sends the lottery to LotteryController, shows the result, and invites the other owners whose campsites
 * were added. View Waitlist opens LotteryManagementActivity.
 * Outstanding issues: Past dates are only blocked when editing, not when creating a lottery.
 * There is no inbox screen yet, so the other owners' invites can only be seen in the admin logs.
 */
class LotteryEditActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CAMPSITE_ID = "campsiteId"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)
        setContent {
            CampsiteLotterySystemTheme {
                LotteryEditScreen(campsiteId = campsiteId, onBack = { finish() })
            }
        }
    }
}

/**
 * Shows the owner's lottery screen for a campsite.
 * If the campsite has no lottery, the owner fills in the form and publishes one.
 * If it has one, the screen shows its details, with an Edit Lottery button until registration ends.
 *
 * @param campsiteId the campsite the lottery is for, or null if none was given
 * @param modifier layout changes from the screen that shows this one
 * @param onBack called by the header's back button; no back button when null
 */
@Composable
fun LotteryEditScreen(campsiteId: String?, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val ownerId = remember { getCurrentUserId(context) }
    var numberOfWinners by remember { mutableStateOf("") }
    var waitlistCapacity by remember { mutableStateOf("") }
    var registrationStart by remember { mutableStateOf<Date?>(null) }
    var registrationEnd by remember { mutableStateOf<Date?>(null) }
    var bookingStart by remember { mutableStateOf<Date?>(null) }
    var bookingEnd by remember { mutableStateOf<Date?>(null) }
    var statusMessage by remember { mutableStateOf("") }
    var savedLottery by remember { mutableStateOf<Lottery?>(null) }
    var isLoading by remember { mutableStateOf(campsiteId != null) }
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }
    var isSaving by remember { mutableStateOf(false) }
    val campsiteController = remember { CampsiteController(FirestoreCampsiteDB()) }
    val notificationController = remember { NotificationController(FirestoreNotificationDB()) }
    var ownerCampsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    var otherCampsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    var takenCampsiteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCampsiteIds by remember { mutableStateOf(setOfNotNull(campsiteId)) }
    var isEditing by remember { mutableStateOf(false) }

    LaunchedEffect(campsiteId) {
        if (campsiteId != null) {
            lotteryController.getLotteryForCampsite(
                campsiteId,
                onSuccess = { lottery ->
                    savedLottery = lottery
                    isLoading = false
                },
                onFailure = { error ->
                    statusMessage = "Could not load: ${error.message}"
                    isLoading = false
                }
            )
        }
    }

    // #16, #111: load every campsite, split them into the owner's and other owners',
    // then find which ones are already in a lottery.
    LaunchedEffect(ownerId) {
        campsiteController.getAllCampsites(
            onSuccess = { campsites ->
                ownerCampsites = campsites.filter { it.ownerId == ownerId }
                otherCampsites = lotteryController.otherOwnersCampsites(campsites, ownerId)
                lotteryController.findCampsitesInALottery(
                    campsites.map { it.id },
                    onSuccess = { taken -> takenCampsiteIds = taken },
                    onFailure = { error -> statusMessage = "Could not check the campsites: ${error.message}" }
                )
            },
            onFailure = { error -> statusMessage = "Could not load the campsites: ${error.message}" }
        )
    }

    // #111: invite the other owners whose campsites were just added to this lottery.
    fun inviteOtherOwners(lottery: Lottery, previousCampsiteIds: List<String>) {
        val invite = lotteryController.buildPoolInvite(
            lottery, previousCampsiteIds, ownerCampsites + otherCampsites, ownerId, Date()
        ) ?: return
        lotteryController.getUsers(
            invite.recipientIds,
            onSuccess = { owners ->
                notificationController.sendNotification(
                    owners, ownerId, invite,
                    onSuccess = { statusMessage = "Saved. The other owners were notified." },
                    onFailure = { error -> statusMessage = "Could not notify the other owners: ${error.message}" }
                )
            },
            onFailure = { error -> statusMessage = "Could not notify the other owners: ${error.message}" }
        )
    }

    fun publish() {
        val lottery = Lottery(
            ownerId = ownerId,
            campsiteIds = selectedCampsiteIds.toList(),
            registrationStartDate = registrationStart!!,
            registrationEndDate = registrationEnd!!,
            bookingStartDate = bookingStart!!,
            bookingEndDate = bookingEnd!!,
            numberOfWinners = numberOfWinners.toIntOrNull() ?: 0,
            // #34: blank means no limit. Anything that isn't a whole number becomes 0, so it shows an error.
            waitlistCapacity = if (waitlistCapacity.isBlank()) null else waitlistCapacity.trim().toIntOrNull() ?: 0
        )
        isSaving = true
        val saved = savedLottery
        if (isEditing && saved != null) {
            // #33: save the owner's changes to the existing lottery.
            lotteryController.editLotteryListing(
                saved,
                lottery,
                Date(),
                onSuccess = { updated ->
                    savedLottery = updated
                    isEditing = false
                    isSaving = false
                    inviteOtherOwners(updated, saved.campsiteIds)
                    statusMessage = "Changes saved."
                },
                onInvalid = { errors ->
                    statusMessage = errors.joinToString("\n")
                    isSaving = false
                },
                onFailure = { error ->
                    statusMessage = "Could not save changes: ${error.message}"
                    isSaving = false
                }
            )
        } else {
            lotteryController.createLotteryListing(
                lottery,
                onSuccess = { id ->
                    statusMessage = "Saved lottery: $id"
                    savedLottery = lottery.copy(id = id)
                    isSaving = false
                    inviteOtherOwners(lottery.copy(id = id), emptyList())
                },
                onInvalid = { errors ->
                    statusMessage = errors.joinToString("\n")
                    isSaving = false
                },
                onFailure = { error ->
                    statusMessage = "Could not save: ${error.message}"
                    isSaving = false
                }
            )
        }
    }

    val formIsFilled = numberOfWinners.isNotBlank() &&
            registrationStart != null && registrationEnd != null &&
            bookingStart != null && bookingEnd != null

    AppPage(
        title = "Lottery & Waitlist",
        subtitle = "Create a draw or update its settings. " +
                lotteryController.campsiteNames(listOfNotNull(campsiteId), ownerCampsites).joinToString(),
        onBack = onBack,
        modifier = modifier
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading) LoadingRow()

            if (!isLoading && (savedLottery == null || isEditing)) {
                // #16: the owner picks which campsites go in this lottery.
                SectionCard("Campsites · single or pooled") {
                    val thisLotteryIds = savedLottery?.campsiteIds ?: emptyList()
                    CampsiteCheckGrid(
                        campsites = ownerCampsites,
                        selectedIds = selectedCampsiteIds,
                        isLocked = { it.id == campsiteId },
                        isTaken = { it.id in takenCampsiteIds && it.id !in thisLotteryIds },
                        onToggle = { id, checked ->
                            selectedCampsiteIds = if (checked) selectedCampsiteIds + id else selectedCampsiteIds - id
                        }
                    )
                    // #111: other owners' campsites for a pooled lottery.
                    if (otherCampsites.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Campsites from other owners", style = MaterialTheme.typography.labelMedium, color = MutedText)
                        Spacer(Modifier.height(6.dp))
                        CampsiteCheckGrid(
                            campsites = otherCampsites,
                            selectedIds = selectedCampsiteIds,
                            isLocked = { false },
                            isTaken = { it.id in takenCampsiteIds && it.id !in thisLotteryIds },
                            onToggle = { id, checked ->
                                selectedCampsiteIds = if (checked) selectedCampsiteIds + id else selectedCampsiteIds - id
                            }
                        )
                    }
                }

                SectionCard("Registration") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateTimeField("Registration Start", registrationStart, Modifier.weight(1f)) { registrationStart = it }
                        DateTimeField("Registration End", registrationEnd, Modifier.weight(1f)) { registrationEnd = it }
                    }
                }

                SectionCard("Booking Available Period") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateTimeField("Booking Start", bookingStart, Modifier.weight(1f)) { bookingStart = it }
                        DateTimeField("Booking End", bookingEnd, Modifier.weight(1f)) { bookingEnd = it }
                    }
                }

                SectionCard("Lottery Settings") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(
                            numberOfWinners, { numberOfWinners = it }, "Winners to Draw", Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        // #34: optional limit on the waitlist. Leave it blank for no limit.
                        AppTextField(
                            waitlistCapacity, { waitlistCapacity = it }, "Capacity (optional)", Modifier.weight(1f),
                            placeholder = "Unlimited",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }

                Text(
                    if (isEditing) "Existing lottery: update" else "New lottery: publish",
                    style = MaterialTheme.typography.labelSmall, color = MutedText
                )
                if (isEditing) {
                    PrimaryButton(if (isSaving) "Saving..." else "Update Lottery Settings", { publish() },
                        Modifier.fillMaxWidth(), enabled = formIsFilled && !isSaving)
                    OutlineOrangeButton("Cancel", { isEditing = false; statusMessage = "" }, Modifier.fillMaxWidth())
                } else {
                    PrimaryButton(if (isSaving) "Publishing..." else "Publish Lottery Listing", { publish() },
                        Modifier.fillMaxWidth(), enabled = formIsFilled && !isSaving)
                }
            }

            if (statusMessage.isNotEmpty()) {
                Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = Charcoal)
            }

            savedLottery?.takeIf { !isEditing }?.let { saved ->
                SectionCard("Current lottery", trailing = {
                    if (isRegistrationOpen(saved, Date())) StatusChip("Registration open")
                    else StatusChip(saved.status.ifBlank { "Scheduled" }.replaceFirstChar { it.uppercase() }, BlockedGrey, MutedText)
                }) {
                    // #111: look up names in every campsite, so other owners' campsites show by name too.
                    InfoRow("Campsites", lotteryController.pooledCampsiteNames(saved.campsiteIds, ownerCampsites + otherCampsites, ownerId).joinToString(", "))
                    InfoRow("Winners to draw", saved.numberOfWinners.toString())
                    InfoRow("Waitlist capacity", saved.waitlistCapacity?.toString() ?: "Unlimited")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabeledValueBox("Registration Start", formatDateTime(saved.registrationStartDate), Modifier.weight(1f))
                        LabeledValueBox("Registration End", formatDateTime(saved.registrationEndDate), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LabeledValueBox("Booking Start", formatDateTime(saved.bookingStartDate), Modifier.weight(1f))
                        LabeledValueBox("Booking End", formatDateTime(saved.bookingEndDate), Modifier.weight(1f))
                    }
                }
                PrimaryButton("View Waitlist & Winners", {
                    context.startActivity(
                        Intent(context, LotteryManagementActivity::class.java)
                            .putExtra(LotteryManagementActivity.EXTRA_CAMPSITE_ID, campsiteId)
                    )
                }, Modifier.fillMaxWidth())
                // #33: the owner can change the lottery until registration ends.
                if (saved.canBeEdited(Date())) {
                    OutlineOrangeButton("Edit Lottery", {
                        numberOfWinners = saved.numberOfWinners.toString()
                        waitlistCapacity = saved.waitlistCapacity?.toString() ?: ""
                        registrationStart = saved.registrationStartDate
                        registrationEnd = saved.registrationEndDate
                        bookingStart = saved.bookingStartDate
                        bookingEnd = saved.bookingEndDate
                        selectedCampsiteIds = saved.campsiteIds.toSet()
                        statusMessage = ""
                        isEditing = true
                    }, Modifier.fillMaxWidth())
                } else {
                    Text("This lottery can't be changed because registration has ended.",
                        style = MaterialTheme.typography.bodySmall, color = MutedText)
                }
            }
        }
    }
}

/** Two-column grid of campsite checkboxes, like the storyboard's "Campsites · single or pooled" box. */
@Composable
private fun CampsiteCheckGrid(
    campsites: List<Campsite>,
    selectedIds: Set<String>,
    isLocked: (Campsite) -> Boolean,
    isTaken: (Campsite) -> Boolean,
    onToggle: (String, Boolean) -> Unit
) {
    if (campsites.isEmpty()) {
        Text("No campsites yet.", color = MutedText, style = MaterialTheme.typography.bodySmall)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        campsites.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { campsite ->
                    val locked = isLocked(campsite)
                    val taken = isTaken(campsite)
                    val checked = campsite.id in selectedIds
                    Row(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (checked) BrandOrangeLight else FieldSurface)
                            .border(1.dp, if (checked) BrandOrange else CardBorder, RoundedCornerShape(8.dp))
                            .clickable(enabled = !locked && !taken) { onToggle(campsite.id, !checked) }
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = !locked && !taken,
                            onCheckedChange = { onToggle(campsite.id, it) },
                            colors = CheckboxDefaults.colors(checkedColor = BrandOrange, disabledCheckedColor = BrandOrange.copy(alpha = 0.6f))
                        )
                        Column {
                            Text(campsite.name, style = MaterialTheme.typography.labelMedium, maxLines = 2)
                            when {
                                locked -> Text("this campsite", style = MaterialTheme.typography.labelSmall, color = MutedText)
                                taken -> Text("already in a lottery", style = MaterialTheme.typography.labelSmall, color = MutedText)
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * A box that lets the owner pick a date, then a time (storyboard style: small label, bold value).
 *
 * @param label what the date is for, like "Registration start"
 * @param value the chosen date and time, or null if none is picked yet
 * @param onValueChange called with the new date and time when the owner presses OK
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(label: String, value: Date?, modifier: Modifier = Modifier, onValueChange: (Date) -> Unit) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val dateState = rememberDatePickerState()
    val timeState = rememberTimePickerState()

    LabeledValueBox(
        label = label,
        value = if (value == null) "Tap to choose" else formatDateTime(value),
        modifier = modifier,
        onClick = { showDatePicker = true }
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    enabled = dateState.selectedDateMillis != null,
                    onClick = {
                        showDatePicker = false
                        showTimePicker = true
                    }
                ) { Text("Next", color = BrandOrangeDark) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel", color = Charcoal) }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = CardSurface,
            title = { Text(label) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val dateMillis = dateState.selectedDateMillis
                    if (dateMillis != null) {
                        onValueChange(combineDateAndTime(dateMillis, timeState.hour, timeState.minute))
                    }
                    showTimePicker = false
                }) { Text("OK", color = BrandOrangeDark) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel", color = Charcoal) }
            }
        )
    }
}

/**
 * Joins the date from the date picker with the hour and minute from the time picker.
 * The date picker gives the day in UTC, so the day is read in UTC and then set in local time.
 *
 * @param dateMillis the picked date in milliseconds (UTC)
 * @param hour the picked hour, 0 to 23
 * @param minute the picked minute
 * @return the picked date and time in the phone's time zone
 */
fun combineDateAndTime(dateMillis: Long, hour: Int, minute: Int): Date {
    val pickedDate = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    pickedDate.timeInMillis = dateMillis

    val result = Calendar.getInstance()
    result.clear()
    result.set(
        pickedDate.get(Calendar.YEAR),
        pickedDate.get(Calendar.MONTH),
        pickedDate.get(Calendar.DAY_OF_MONTH),
        hour,
        minute
    )
    return result.time
}

/**
 * Formats a date for the screen, like "Nov 29, 2026 12:00 AM".
 *
 * @param date the date to show
 * @return the date and time as text
 */
fun formatDateTime(date: Date): String {
    return SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(date)
}
