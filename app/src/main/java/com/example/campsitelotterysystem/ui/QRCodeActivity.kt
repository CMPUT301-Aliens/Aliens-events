package com.example.campsitelotterysystem.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme
import android.content.ContentValues
import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.model.Campsite
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder



class QRCodeActivity : ComponentActivity(){
    companion object {
        const val EXTRA_CAMPSITE_ID = "campsiteId"
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)

        setContent {
            CampsiteLotterySystemTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    QRCodeScreen(
                        campsiteId,
                        onBack = { finish()} ,
                        modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun QRCodeScreen(campsiteId : String?, onBack : () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val controller = remember {CampsiteController(FirestoreCampsiteDB())}
    var campsite by remember {mutableStateOf<Campsite?>(null)}
    var qrBitmap by remember {mutableStateOf<Bitmap?>(null)}
    var message by remember {mutableStateOf("Loading...")}

    LaunchedEffect(campsiteId) {
        if (campsiteId == null) {
            message = "No campsite was given."
            return@LaunchedEffect
        }
        controller.getCampsite(
            campsiteId,
            onSuccess = {found ->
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
                        onFailure = {error -> message = "Could not create the QR code : ${error.message}"}
                    )
                }
            },
            onFailure = { message = "Could not load the campsite."}
        )
    }
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        ScreenHeader("Share Campsite", onBack)
        Text("Use this QR code on posters, flyers, and promotional materials.", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(16.dp))

        campsite?.let {Text(it.name, style = MaterialTheme.typography.titleLarge)}
        if (message.isNotEmpty()) Text(message)
        Spacer(modifier = Modifier.height(16.dp))


        qrBitmap?.let {bitmap ->
            Image(bitmap = bitmap.asImageBitmap(), contentDescription = "Campsite QR code", modifier = Modifier.size(260.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(campsite?.qrCodeData ?:"", style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(24.dp))

            OutlinedButton(
                onClick = {saveQrToGallery(context, bitmap, campsite?.name ?: "campsite")},
                modifier = Modifier.fillMaxWidth()
            ) { Text("Download Image")}
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "check out ${campsite?.name}: ${campsite?.qrCodeData}")
                    }
                    context.startActivity(Intent.createChooser(share, "share campsite"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {Text("Share Link")}
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {Text("Back")}
    }
}


fun saveQrToGallery(context: Context, bitmap: Bitmap, name : String) {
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
        context.contentResolver.openOutputStream(uri)?.use {bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)}
        Toast.makeText(context, "QR code saved to pictures", Toast.LENGTH_SHORT).show()
    }
    catch (e:Exception) {
        Toast.makeText(context, "Could not save the QR code", Toast.LENGTH_SHORT).show()
    }
}