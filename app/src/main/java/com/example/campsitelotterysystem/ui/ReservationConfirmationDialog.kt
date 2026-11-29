package com.example.campsitelotterysystem.ui

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.model.Reservation
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Purpose : Displays an on-screen confirmation popup after an entrant confirms a campsite reservation and allows you to download a CSV (US 01.05.01)
 * Role : Shows Booking ID, campsite name and location, check-in/check-out dates, total cost, CSV download, and a "Done" button to dismiss
 * Outstanding issues : none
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
            // 3. Fallback for older Android versions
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
    val sortedDates = remember(reservation.reservedDates) {
        reservation.reservedDates.sorted()
    }

    val checkInText = sortedDates.firstOrNull()?.let { dateFormat.format(it) } ?: "N/A"
    val checkOutText = if (sortedDates.size > 1) {
        dateFormat.format(sortedDates.last())
    } else {
        checkInText
    }
    val formattedCost = String.format(Locale.US, "$%.2f", reservation.totalCost)

    Box(modifier = Modifier.fillMaxSize()) {
        AlertDialog(
            onDismissRequest = onDone,
            title = {
                Text(
                    text = "Reservation Confirmed!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Your campsite stay has been booked. Here are your confirmation details:",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text("Booking ID: ${reservation.id}", fontWeight = FontWeight.SemiBold)
                    Text("Campsite: ${reservation.campsiteName}")
                    Text("Location: ${reservation.campsiteLocation}")
                    Text("Check-in Date: $checkInText")
                    Text("Check-out Date: $checkOutText")
                    Text("Total Cost: $formattedCost", fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Export as CSV button
                    Button(
                        onClick = {
                            val success = saveReservationAsCsv(context, reservation, checkInText, checkOutText, formattedCost)
                            // Display a temporary banner stating success or failure
                            scope.launch {
                                if (success) {
                                    snackbarHostState.showSnackbar("CSV saved to Downloads folder!")
                                } else {
                                    snackbarHostState.showSnackbar("Failed to save CSV.")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export as CSV")
                    }
                    Button(
                        onClick = onDone,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Done")
                    }
                }
            }
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
        )
    }
}