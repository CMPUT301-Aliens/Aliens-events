package com.example.campsitelotterysystem.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Purpose : "Reservation Confirmed!" screen shown after an entrant confirms a campsite reservation
 *           (US 01.05.01, 01.05.02), laid out like the storyboard: booking reference in the orange
 *           header, a Booking Details card, Download / Export, and Directions / Location.
 * Role : Full-screen pop-up. Shows Booking ID, campsite name and location, dates, guests, total cost,
 *        a CSV download, "Open in Maps", and a "Done" button to dismiss.
 * Outstanding issues : The storyboard's "Send Notification Receipt" button is not built.
 */
fun saveReservationAsCsv(context: Context, reservation: Reservation, checkIn: String, checkOut: String, cost: String): Boolean {
    // format the CSV string with headers and the actual reservation data
    val csvContent = "Booking ID,Campsite,Location,Check-in,Check-out,Total Cost\n" +
            "\"${reservation.id}\",\"${reservation.campsiteName}\",\"${reservation.campsiteLocation}\",\"$checkIn\",\"$checkOut\",\"$cost\""

    return try {
        // use MediaStore API to safely write to the public Downloads folder
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "Reservation_${reservation.id}.csv")
                put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { it.write(csvContent.toByteArray()) }
                true
            } else false
        } else {
            // Fallback for older Android versions
            val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (downloadsDir != null) {
                val file = java.io.File(downloadsDir, "Reservation_${reservation.id}.csv")
                file.writeText(csvContent)
                true
            } else false
        }
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}

@Composable
fun ReservationConfirmationDialog(
    reservation: Reservation,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    val sortedDates = remember(reservation.reservedDates) { reservation.reservedDates.sorted() }

    val checkInText = sortedDates.firstOrNull()?.let { dateFormat.format(it) } ?: "N/A"
    val checkOutText = if (sortedDates.size > 1) dateFormat.format(sortedDates.last()) else checkInText
    val formattedCost = String.format(Locale.US, "$%.2f", reservation.totalCost)

    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            AppPage(
                title = "Reservation Confirmed!",
                subtitle = "Booking Reference ID: ${reservation.id}",
                onBack = onDone,
                applyStatusBarPadding = false
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Your campsite stay has been booked. Here are your confirmation details:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )

                    SectionCard("Booking Details", trailing = { StatusChip("Confirmed", SuccessGreenLight, SuccessGreen) }) {
                        Text(reservation.campsiteName, style = MaterialTheme.typography.titleMedium)
                        Text(reservation.campsiteLocation, style = MaterialTheme.typography.bodySmall, color = MutedText)
                        Spacer(Modifier.height(8.dp))
                        InfoRow("Check-in", checkInText)
                        InfoRow("Check-out", checkOutText)
                        InfoRow("Nights", sortedDates.size.toString())
                        InfoRow("Occupancy booked", "${reservation.numberOfGuests} guests")
                        InfoRow("Total cost", formattedCost)
                    }

                    SectionCard("Download / Export") {
                        SuccessButton("Download Confirmation (CSV)", {
                            val success = saveReservationAsCsv(context, reservation, checkInText, checkOutText, formattedCost)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (success) "CSV saved to Downloads folder!" else "Failed to save CSV."
                                )
                            }
                        }, Modifier.fillMaxWidth())
                    }

                    SectionCard("Directions / Location") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFDDE8D5)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(16.dp).clip(CircleShape).background(BrandOrangeDark))
                                Spacer(Modifier.height(4.dp))
                                Text(reservation.campsiteLocation, style = MaterialTheme.typography.labelSmall, color = Charcoal)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlineOrangeButton("Open in Maps", {
                            val uri = Uri.parse("geo:0,0?q=${Uri.encode("${reservation.campsiteName}, ${reservation.campsiteLocation}")}")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                .onFailure { scope.launch { snackbarHostState.showSnackbar("No map app found on this phone.") } }
                        }, Modifier.fillMaxWidth())
                    }

                    PrimaryButton("Done", onDone, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                }
            }

            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
    }
}
