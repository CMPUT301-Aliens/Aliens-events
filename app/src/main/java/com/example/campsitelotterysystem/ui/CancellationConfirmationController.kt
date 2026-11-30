package com.example.campsitelotterysystem.ui

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.ReservationController
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Purpose : US 01.07.02 - confirms a cancelled reservation on screen, says a notification was sent,
 *           and lets the entrant download the cancellation as a CSV file.
 * Role : Shown by MyBookingsScreen right after ReservationController.cancelReservation succeeds.
 *        The CSV text comes from ReservationController.buildCancellationCsv.
 */
@Composable
fun CancellationConfirmationDialog(
    reservation: Reservation,
    onDone: () -> Unit,
    controller: ReservationController = remember { ReservationController() }
) {
    val context = LocalContext.current
    var saveMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val nights = reservation.reservedDates.sorted()
    val dates = if (nights.isNotEmpty()) {
        "${dateFormat.format(nights.first())} – ${dateFormat.format(nights.last())}"
    } else {
        "${dateFormat.format(reservation.checkIn)} – ${dateFormat.format(reservation.checkOut)}"
    }

    AlertDialog(
        onDismissRequest = onDone,
        containerColor = CardSurface,
        title = { Text("Reservation Cancelled", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip("Cancelled", DangerRedLight, DangerRed)
                Text(reservation.campsiteName.ifBlank { "Campsite" }, style = MaterialTheme.typography.titleSmall)
                InfoRow("Booking ID", reservation.id)
                InfoRow("Dates", dates)
                InfoRow("Refund", if (reservation.refunded) "Refunded" else "Not issued automatically")
                Text(
                    "A cancellation notification has been sent to you (if notifications are on).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText
                )
                saveMessage?.let { (text, ok) ->
                    if (ok) StatusChip(text, SuccessGreenLight, SuccessGreen) else StatusChip(text, DangerRedLight, DangerRed)
                }
                Spacer(Modifier.height(4.dp))
                SuccessButton("Download Cancellation (CSV)", {
                    val ok = saveCancellationCsv(context, reservation.id, controller.buildCancellationCsv(reservation))
                    saveMessage = if (ok) "Saved to Downloads" to true else "Could not save the CSV" to false
                }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = { PrimaryButton("Done", onDone) }
    )
}

/** Saves the cancellation CSV to the Downloads folder. Returns true if it was written. */
fun saveCancellationCsv(context: Context, reservationId: String, csv: String): Boolean {
    val fileName = "Cancellation_$reservationId.csv"
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return false
            context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) } ?: return false
            true
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
            java.io.File(dir, fileName).writeText(csv)
            true
        }
    } catch (e: Exception) {
        false
    }
}
