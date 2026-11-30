package com.example.campsitelotterysystem.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import com.google.firebase.firestore.GeoPoint
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Purpose : one form for registering a new campsite, viewing a campsite's details, and editing it
 *           (US 02.01.01 - 02.01.04), laid out as the storyboard's two steps:
 *           Step 1 "Campsite details" (name, description, price, occupancy, tags) and
 *           Step 2 "Location, photos & policies" (location, coordinates, images, rules, dates).
 * Role : no campsiteID = new campsite form, with an ID = prefilled form to view, edit and update.
 * Design pattern : Dependency Injection, the campsiteDB is passed in through the constructor (tests can use fake database).
 * Outstanding issues : The storyboard's tap-to-drop-a-pin map is entered as latitude / longitude.
 */
class CampsiteEditActivity : ComponentActivity() {
    companion object {
        // key for passing a campsite ID into this screen
        const val EXTRA_CAMPSITE_ID = "campsiteID"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val controller = CampsiteController(FirestoreCampsiteDB())
        val ownerId = getCurrentUserId(this)
        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)

        setContent {
            CampsiteLotterySystemTheme {
                CampsiteEditScreen(controller, ownerId, campsiteId, onDone = { finish() })
            }
        }
    }
}

const val MAX_PROMO_IMAGES = 3

/**
 * the campsite form. Empty for a new campsite; filled and locked for an existing one until "Edit".
 */
@Composable
fun CampsiteEditScreen(
    controller: CampsiteController,
    ownerId: String,
    campsiteId: String?,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val isNew = campsiteId == null

    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var maxOcc by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var rules by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    var images by remember { mutableStateOf<List<String>>(emptyList()) }
    var availableDates by remember { mutableStateOf<List<Date>>(emptyList()) }

    var loaded by remember { mutableStateOf(Campsite()) }
    var editing by remember { mutableStateOf(isNew) }
    var errorText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(1) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val encoded = imageUriToBase64(context, uri)
            if (encoded != null) images = images + encoded
            else errorText = "Could not read that image."
        }
    }

    LaunchedEffect(campsiteId) {
        if (campsiteId != null) {
            controller.getCampsite(
                campsiteId,
                onSuccess = { found ->
                    if (found != null) {
                        loaded = found
                        name = found.name
                        location = found.location
                        description = found.description
                        maxOcc = found.maximumOccupancy.toString()
                        price = found.pricePerNight.toString()
                        tags = found.tags.joinToString(",")
                        rules = found.rulesAndPolicy
                        latitude = found.coordinates?.latitude?.toString() ?: ""
                        longitude = found.coordinates?.longitude?.toString() ?: ""
                        images = found.promotionalImages
                        availableDates = found.availableDates
                    } else {
                        errorText = "Campsite not found"
                    }
                },
                onFailure = { errorText = "couldn't load campsite." }
            )
        }
    }

    fun resetToLoaded() {
        name = loaded.name
        location = loaded.location
        description = loaded.description
        maxOcc = loaded.maximumOccupancy.toString()
        price = loaded.pricePerNight.toString()
        tags = loaded.tags.joinToString(",")
        rules = loaded.rulesAndPolicy
        latitude = loaded.coordinates?.latitude?.toString() ?: ""
        longitude = loaded.coordinates?.longitude?.toString() ?: ""
        images = loaded.promotionalImages
        availableDates = loaded.availableDates
        errorText = ""
        editing = false
    }

    fun save() {
        isSaving = true
        val campsite = loaded.copy(
            name = name.trim(),
            location = location.trim(),
            description = description.trim(),
            maximumOccupancy = maxOcc.toIntOrNull() ?: 0,
            pricePerNight = price.toDoubleOrNull() ?: 0.0,
            tags = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            rulesAndPolicy = rules.trim(),
            averageRating = loaded.averageRating,
            ratingCount = loaded.ratingCount,
            coordinates = run {
                val lat = latitude.toDoubleOrNull()
                val lng = longitude.toDoubleOrNull()
                if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) GeoPoint(lat, lng) else null
            },
            promotionalImages = images,
            availableDates = availableDates,
        )
        if (isNew) {
            controller.registerCampsite(
                campsite, ownerId,
                onSuccess = {
                    Toast.makeText(context, "Campsite registered", Toast.LENGTH_SHORT).show()
                    onDone()
                },
                onInvalid = { errors -> errorText = errors.joinToString("\n"); isSaving = false },
                onFailure = { errorText = "Could not save campsite."; isSaving = false }
            )
        } else {
            controller.updateCampsite(
                campsite,
                onSuccess = {
                    Toast.makeText(context, "Changes saved", Toast.LENGTH_SHORT).show()
                    loaded = campsite
                    errorText = ""
                    editing = false
                    isSaving = false
                },
                onInvalid = { errors -> errorText = errors.joinToString("\n"); isSaving = false },
                onFailure = { errorText = "Could not save changes."; isSaving = false }
            )
        }
    }

    BackHandler(enabled = step == 2) { step = 1 }

    AppPage(
        title = when {
            isNew -> "Create Campsite"
            editing -> "Edit Campsite"
            else -> "Campsite Details"
        },
        subtitle = if (step == 1) "Set the essentials for your campsite listing" else "Location, photos & policies",
        onBack = { if (step == 2) step = 1 else onDone() },
        headerBottom = {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip("Create", if (isNew) Color.White else BrandOrangeLight.copy(alpha = 0.5f),
                    if (isNew) BrandOrangeDark else Color.White)
                StatusChip("Edit", if (!isNew) Color.White else BrandOrangeLight.copy(alpha = 0.5f),
                    if (!isNew) BrandOrangeDark else Color.White)
            }
        }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Step $step of 2", style = MaterialTheme.typography.titleMedium)
                    Text(if (step == 1) "Campsite details" else "Location, photos & policies",
                        style = MaterialTheme.typography.bodySmall, color = MutedText)
                }
            }

            if (step == 1) {
                SectionCard("Campsite details") {
                    AppTextField(name, { name = it }, "Campsite Name", Modifier.fillMaxWidth(), enabled = editing)
                    Spacer(Modifier.height(8.dp))
                    AppTextField(description, { description = it }, "Description & Amenities", Modifier.fillMaxWidth(),
                        enabled = editing, singleLine = false, minLines = 3,
                        placeholder = "Private campsite with cookhouse, picnic table, fire ring...")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(price, { price = it }, "Nightly Price ($)", Modifier.weight(1f), enabled = editing,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        AppTextField(maxOcc, { maxOcc = it }, "Maximum Occupancy", Modifier.weight(1f), enabled = editing,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                    Spacer(Modifier.height(8.dp))
                    AppTextField(tags, { tags = it }, "Category / Tags", Modifier.fillMaxWidth(), enabled = editing,
                        placeholder = "Backcountry, Glamping, Pet friendly")
                    Text("Separate tags with commas.", style = MaterialTheme.typography.labelSmall, color = MutedText)
                }
            } else {
                // ----------------------------------- geolocation
                SectionCard("Geolocation Picker") {
                    AppTextField(location, { location = it }, "Location", Modifier.fillMaxWidth(), enabled = editing,
                        placeholder = "Banff, AB")
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(latitude, { latitude = it }, "Latitude", Modifier.weight(1f), enabled = editing,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        AppTextField(longitude, { longitude = it }, "Longitude", Modifier.weight(1f), enabled = editing,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    Text("Used for the interactive map on your listing.", style = MaterialTheme.typography.labelSmall, color = MutedText)
                }

                // ----------------------------------- images
                SectionCard("Image Uploader", trailing = {
                    Text("${images.size}/$MAX_PROMO_IMAGES", style = MaterialTheme.typography.labelSmall, color = MutedText)
                }) {
                    if (images.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            images.forEach { data ->
                                val bitmap = remember(data) { base64ToBitmap(data) }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Promotional Image",
                                            modifier = Modifier.size(90.dp).clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        CampsiteThumb(data, Modifier.size(90.dp))
                                    }
                                    if (editing) {
                                        TextButton(onClick = { images = images - data }) { Text("Remove", color = DangerRed) }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (editing && images.size < MAX_PROMO_IMAGES) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(FieldSurface)
                                .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Add photos here", style = MaterialTheme.typography.labelLarge)
                            Text("Promotional campsite photos", style = MaterialTheme.typography.labelSmall, color = MutedText)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Browse files",
                                style = MaterialTheme.typography.labelMedium,
                                color = Charcoal,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CardSurface)
                                    .border(BorderStroke(1.dp, CardBorder), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    } else if (images.isEmpty()) {
                        Text("No images yet.", color = MutedText)
                    }
                }

                // ----------------------------------- rules
                SectionCard("Rules & Policies") {
                    AppTextField(rules, { rules = it }, "Rules & Policies", Modifier.fillMaxWidth(), enabled = editing,
                        singleLine = false, minLines = 3,
                        placeholder = "Quiet hours 10 PM-7 AM. Check-in after 3 PM. Cancellation allowed up to 7 days before arrival.")
                }

                // ----------------------------------- available dates
                SectionCard("Available Dates") {
                    AvailableDatesField(availableDates, enabled = editing) { availableDates = it }
                }
            }

            if (errorText.isNotEmpty()) {
                Text(errorText, color = MaterialTheme.colorScheme.error)
            }

            // ----------------------------------- buttons
            if (!editing) {
                if (step == 1) {
                    PrimaryButton("Continue to Step 2", { step = 2 }, Modifier.fillMaxWidth())
                } else {
                    OutlineOrangeButton("Back to Step 1", { step = 1 }, Modifier.fillMaxWidth())
                }
                DarkButton("Edit Campsite", { editing = true }, Modifier.fillMaxWidth())
                OutlineOrangeButton("Back", onDone, Modifier.fillMaxWidth())
            } else if (step == 1) {
                PrimaryButton("Continue to Step 2", { step = 2 }, Modifier.fillMaxWidth())
                Text("You can review and publish on the next step.",
                    style = MaterialTheme.typography.labelSmall, color = MutedText,
                    modifier = Modifier.align(Alignment.CenterHorizontally))
                OutlineOrangeButton("Cancel", { if (isNew) onDone() else resetToLoaded() }, Modifier.fillMaxWidth())
            } else {
                Text("Create: publish · Edit: update details",
                    style = MaterialTheme.typography.labelSmall, color = MutedText)
                OutlineOrangeButton("Back to Step 1", { step = 1 }, Modifier.fillMaxWidth())
                if (isNew) {
                    PrimaryButton(if (isSaving) "Publishing..." else "Publish Campsite", { save() },
                        Modifier.fillMaxWidth(), enabled = !isSaving)
                } else {
                    PrimaryButton(if (isSaving) "Saving..." else "Update Campsite Details", { save() },
                        Modifier.fillMaxWidth(), enabled = !isSaving)
                }
                OutlineOrangeButton("Cancel", { if (isNew) onDone() else { resetToLoaded(); step = 1 } }, Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvailableDatesField(dates: List<Date>, enabled: Boolean, onDatesChange: (List<Date>) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val rangeState = rememberDateRangePickerState()
    val dateFormat = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    var removing by remember { mutableStateOf(false) }

    Column {
        if (dates.isEmpty()) Text("No available dates yet.", color = MutedText)
        dates.sorted().forEach { date ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dateFormat.format(date), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (enabled) {
                    TextButton(onClick = { onDatesChange(dates.filter { dayKey(it) != dayKey(date) }) }) {
                        Text("Remove", color = DangerRed)
                    }
                }
            }
        }
        if (enabled) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlineOrangeButton("Add available dates", { removing = false; showPicker = true }, Modifier.weight(1f))
                OutlineOrangeButton("Mark unavailable", { removing = true; showPicker = true }, Modifier.weight(1f))
            }
            if (dates.isNotEmpty()) {
                TextButton(onClick = { onDatesChange(emptyList()) }) { Text("Clear all", color = DangerRed) }
            }
        }
    }

    if (showPicker) {
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    enabled = rangeState.selectedStartDateMillis != null,
                    onClick = {
                        val start = rangeState.selectedStartDateMillis
                        val end = rangeState.selectedEndDateMillis ?: start
                        if (start != null && end != null) {
                            onDatesChange(
                                if (removing) removeDayRange(dates, start, end)
                                else addDayRange(dates, start, end)
                            )
                        }
                        showPicker = false
                    }
                ) { Text(if (removing) "Make unavailable" else "Add", color = BrandOrangeDark) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancel", color = Charcoal) }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.weight(1f))
        }
    }
}

fun addDayRange(existing: List<Date>, startMillis: Long, endMillis: Long): List<Date> {
    val result = existing.toMutableList()
    val keys = existing.map { dayKey(it) }.toMutableSet()
    val last = combineDateAndTime(endMillis, 0, 0)
    val day = Calendar.getInstance().apply { time = combineDateAndTime(startMillis, 0, 0) }
    while (!day.time.after(last)) {
        val key = dayKey(day.time)
        if (key !in keys) {
            result.add(day.time)
            keys.add(key)
        }
        day.add(Calendar.DAY_OF_MONTH, 1)
    }
    return result.sorted()
}

fun removeDayRange(existing: List<Date>, startMillis: Long, endMillis: Long): List<Date> {
    val first = dayKey(combineDateAndTime(startMillis, 0, 0))
    val last = dayKey(combineDateAndTime(endMillis, 0, 0))
    return existing.filter { dayKey(it) !in first..last }
}

fun imageUriToBase64(context: Context, uri: Uri, maxSize: Int = 800): String? {
    return try {
        val original = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return null
        val scale = minOf(1f, maxSize.toFloat() / maxOf(original.width, original.height))
        val resized = Bitmap.createScaledBitmap(
            original,
            (original.width * scale).toInt().coerceAtLeast(1),
            (original.height * scale).toInt().coerceAtLeast(1),
            true
        )
        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 70, out)
        "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }
}

fun base64ToBitmap(data: String): Bitmap? {
    return try {
        val bytes = Base64.decode(data.substringAfter(","), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: Exception) {
        null
    }
}
