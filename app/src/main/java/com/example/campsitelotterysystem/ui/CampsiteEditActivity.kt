package com.example.campsitelotterysystem.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import com.google.firebase.firestore.GeoPoint
import java.io.ByteArrayOutputStream
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.material3.DateRangePicker



/**
 * Purpose : one form for registering a new campsite , viewing a campsite details , and editing a campsite.
 * Role : no campsiteID = new campsite form  , with an ID = prefilled form to edit and update.
 * Design pattern : Dependency Injection the campsiteDB is passed in through the constructor (tests can use fake database).
 * Outstanding issues : available dates, upload photo to be done in final checkpoint
 */

class CampsiteEditActivity : ComponentActivity() {
    companion object {
        // kep for passing a campsite ID into this screen
        const val EXTRA_CAMPSITE_ID = "campsiteID"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val controller = CampsiteController(FirestoreCampsiteDB())
        val ownerId = getCurrentUserId(this)
        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)

        setContent {
            CampsiteLotterySystemTheme {
                CampsiteEditScreen(controller, ownerId, campsiteId, onDone = {finish() })
            }
        }
    }
}

const val MAX_PROMO_IMAGES = 3

/**
 * the campsite form . Empty for a new campsite ; filled and locked for an existing one.
 */
@Composable
fun CampsiteEditScreen(
    controller: CampsiteController,
    ownerId: String,
    campsiteId : String?,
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
    var images by remember { mutableStateOf<List<String>>(emptyList())}
    var availableDates by remember { mutableStateOf<List<Date>>(emptyList())}


    var loaded by remember { mutableStateOf(Campsite()) }
    var editing by remember { mutableStateOf(isNew) }
    var errorText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }


    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        uri -> if (uri != null) {
            val encoded = imageUriToBase64(context , uri)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = if (isNew) "Create Campsite" else "Campsite Details",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Campsite name") }, enabled = editing, modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = location, onValueChange = { location = it },
            label = { Text("Location") }, enabled = editing, modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description & amenities") },
            enabled = editing,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = price,
            onValueChange = { price = it },
            label = { Text("Price per Night ($)") },
            enabled = editing,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        OutlinedTextField(
            value = maxOcc,
            onValueChange = { maxOcc = it },
            label = { Text("Maximum occupancy") },
            enabled = editing,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        OutlinedTextField(
            value = tags,
            onValueChange = { tags = it },
            label = { Text("Tags (required, comma separated)") },
            enabled = editing,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = rules,
            onValueChange = { rules = it },
            label = { Text("Rules & policies") },
            enabled = editing,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = latitude,
            onValueChange = { latitude = it },
            label = { Text("Map Location : latitude") },
            enabled = editing,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        OutlinedTextField(
            value = longitude,
            onValueChange = { longitude = it },
            label = { Text("Map Location : longitude") },
            enabled = editing,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text("Promotional images", style = MaterialTheme.typography.titleMedium)
        if(images.isEmpty()) Text("No images yet.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEach {data ->
                val bitmap = remember(data)  {base64ToBitmap(data)}
                Column(horizontalAlignment = Alignment.CenterHorizontally){
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Promotional Image",
                            modifier = Modifier.size(96.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                    if (editing) {
                        TextButton(onClick = {images = images - data }) {Text("Remove")}
                    }
                }
            }
        }
        if (editing && images.size< MAX_PROMO_IMAGES) {
            OutlinedButton(onClick = {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {Text("Add image (${images.size}/$MAX_PROMO_IMAGES)")}
        }

        Spacer(modifier = Modifier.height(16.dp))
        AvailableDatesField(availableDates, enabled = editing) {availableDates = it}

        Spacer(modifier = Modifier.height(16.dp))

        if (errorText.isNotEmpty()) {
            Text(errorText, color = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!editing) {
                Button(onClick = { editing = true }) { Text("Edit") }
                OutlinedButton(onClick = onDone) { Text("Back") }
            } else {
                Button(
                    enabled = !isSaving,
                    onClick = {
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
                                val latitude = latitude.toDoubleOrNull()
                                val longitude = longitude.toDoubleOrNull()
                                if (latitude != null && longitude != null && latitude in -90.0..90.0 && longitude in -180.0..180.0) GeoPoint(
                                    latitude,
                                    longitude
                                ) else null
                            },
                            promotionalImages = images,
                            availableDates = availableDates,
                        )
                        if (isNew) {
                            controller.registerCampsite(
                                campsite, ownerId,
                                onSuccess = {
                                    Toast.makeText(
                                        context,
                                        "Campsite registered",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onDone()
                                },
                                onInvalid = { errors ->
                                    errorText = errors.joinToString("\n"); isSaving = false
                                },
                                onFailure = {
                                    errorText = "Could not save campsite."; isSaving = false
                                }
                            )
                        } else {
                            controller.updateCampsite(
                                campsite,
                                onSuccess = {
                                    Toast.makeText(context, "Changes saved", Toast.LENGTH_SHORT)
                                        .show()
                                    loaded = campsite
                                    errorText = ""
                                    editing = false
                                    isSaving = false
                                },
                                onInvalid = { errors ->
                                    errorText = errors.joinToString("\n"); isSaving = false
                                },
                                onFailure = {
                                    errorText = "Could not save changes."; isSaving = false
                                }
                            )
                        }
                    }) {
                    Text(if (isNew) "Publish Campsite" else "Update Campsite Details")
                }
                OutlinedButton(onClick = {
                    if (isNew) {
                        onDone()
                    } else {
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
                }) { Text("Cancel") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvailableDatesField(dates : List<Date>, enabled : Boolean, onDatesChange: (List<Date>) -> Unit) {
    var showPicker by remember {mutableStateOf(false)}
    val rangeState = rememberDateRangePickerState()
    val dateFormat = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault() )
    var removing by remember {mutableStateOf(false)}

    Column {
        Text("Available Dates", style = MaterialTheme.typography.titleMedium)
        if (dates.isEmpty()) Text("No available dates yet.")
        dates.sorted().forEach {date ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dateFormat.format(date), modifier = Modifier.weight(1f))
                if (enabled) {
                    TextButton(onClick = {onDatesChange(dates.filter {dayKey(it) != dayKey(date)})}) {
                        Text("Remove")
                    }
                }
            }
        }
        if (enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { removing = false; showPicker = true }) { Text("Add available dates") }
                OutlinedButton(onClick = {
                    removing = true; showPicker = true
                }) { Text("Mark unavailable") }
            }
                if (dates.isNotEmpty()) {
                    TextButton(onClick = { onDatesChange(emptyList()) }) { Text("Clear all") }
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
            ) { Text(if (removing) "Make unavailable" else "Add") }
        },
        dismissButton = {
            TextButton(onClick = { showPicker = false }) { Text("Cancel") }
        }
    ) {
        DateRangePicker(state = rangeState, modifier = Modifier.weight(1f))
    }
}
}

fun addDayRange(existing: List<Date>, startMillis: Long, endMillis: Long): List<Date> {
    val result = existing.toMutableList()
    val keys = existing.map {dayKey(it)}.toMutableSet()
    val last = combineDateAndTime(endMillis, 0, 0)
    val day = Calendar.getInstance().apply {time = combineDateAndTime(startMillis,0,0)}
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
    val first = dayKey(combineDateAndTime(startMillis,0,0))
    val last = dayKey(combineDateAndTime(endMillis,0,0))
    return existing.filter {dayKey(it) !in first..last}
}

fun imageUriToBase64(context: Context, uri: Uri , maxSize: Int = 800) : String? {
    return try {
        val original = context.contentResolver.openInputStream(uri)?.use {BitmapFactory.decodeStream(it)}
            ?: return null
        val scale = minOf(1f, maxSize.toFloat()/maxOf(original.width, original.height))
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











