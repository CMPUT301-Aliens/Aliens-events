package com.example.campsitelotterysystem.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder

/**
 * Purpose : "Share Campsite" screen (US 02.02.01): the campsite's promo QR code, its link,
 *           "Download Image" and "Share Link".
 * Role : Opened from the owner dashboard with EXTRA_CAMPSITE_ID. Asks CampsiteController to create the QR data the first time (generateQrCode), draws the code with ZXing, and saves or shares it.
 * Outstanding issues : Download Image needs Android 10 or newer to save into pictures/ CampsiteLottery
 * citation : QR example app, https://github.com/CoderBDK/QRCodeApp
 *  *             ZXing Android Embedded (BarcodeEncoder), https://github.com/journeyapps/zxing-android-embedded
 *  *             Written with help from Claude (Anthropic)
 */


class QRCodeActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CAMPSITE_ID = "campsiteId"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)

        setContent {
            CampsiteLotterySystemTheme {
                QRCodeScreen(campsiteId, onBack = { finish() })
            }
        }
    }
}

@Composable
fun QRCodeScreen(campsiteId: String?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val controller = remember { CampsiteController(FirestoreCampsiteDB()) }
    var campsite by remember { mutableStateOf<Campsite?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var message by remember { mutableStateOf("Loading...") }

    LaunchedEffect(campsiteId) {
        if (campsiteId == null) {
            message = "No campsite was given."
            return@LaunchedEffect
        }
        controller.getCampsite(
            campsiteId,
            onSuccess = { found ->
                if (found == null) {
                    message = "Campsite not found."
                } else {
                    controller.generateQrCode(
                        found,
                        onSuccess = { withQr ->
                            campsite = withQr
                            qrBitmap = BarcodeEncoder().encodeBitmap(withQr.qrCodeData, BarcodeFormat.QR_CODE, 600, 600)
                            message = ""
                        },
                        onFailure = { error -> message = "Could not create the QR code : ${error.message}" }
                    )
                }
            },
            onFailure = { message = "Could not load the campsite." }
        )
    }

    AppPage(
        title = "Share Campsite",
        subtitle = "Use this QR code on posters, flyers, and promotional materials.",
        onBack = onBack,
        modifier = modifier
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (message.isNotEmpty()) {
                if (message == "Loading...") LoadingRow() else Text(message, color = MutedText)
            }

            campsite?.let { c ->
                SectionCard("Campsite") {
                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Listing Code  ", style = MaterialTheme.typography.labelSmall, color = MutedText)
                        StatusChip(c.id, FieldSurface, Charcoal)
                    }
                    Spacer(Modifier.height(8.dp))
                    LabeledValueBox("Campsite link", c.qrCodeData, Modifier.fillMaxWidth())
                }
            }

            qrBitmap?.let { bitmap ->
                AppCard(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Campsite QR code",
                            modifier = Modifier
                                .size(240.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(androidx.compose.ui.graphics.Color.White)
                        )
                    }
                }

                OutlineOrangeButton(
                    "Download Image",
                    { saveQrToGallery(context, bitmap, campsite?.name ?: "campsite") },
                    Modifier.fillMaxWidth()
                )
                PrimaryButton("Share Link", {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "check out ${campsite?.name}: ${campsite?.qrCodeData}")
                    }
                    context.startActivity(Intent.createChooser(share, "share campsite"))
                }, Modifier.fillMaxWidth())
            }
        }
    }
}

fun saveQrToGallery(context: Context, bitmap: Bitmap, name: String) {
    try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${name}_qr.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CampsiteLottery")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("No place to save")
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Toast.makeText(context, "QR code saved to pictures", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Could not save the QR code", Toast.LENGTH_SHORT).show()
    }
}
