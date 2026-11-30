package com.example.campsitelotterysystem.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.ImageController
import com.example.campsitelotterysystem.db.FirestoreImageDB
import com.example.campsitelotterysystem.model.UploadedImage
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * Purpose : "Media Moderation" (US 03.06.01): a grid of every uploaded image with uploader
 *           info and a "Delete Image" button, plus the "Delete image?" pop-up.
 * Role : Compose layout for the gallery. Shown from the admin menu, or on its own in
 *        ImageGalleryActivity.
 * Outstanding Issues : The storyboard shows the uploader's name and role; only the uploader ID is stored.
 */

val DeleteButtonColor = DangerRed

@Composable
fun ImageGalleryScreen(
    controller: ImageController = remember { ImageController(FirestoreImageDB()) },
    onMenu: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    var images by remember { mutableStateOf<List<UploadedImage>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var imageToDelete by remember { mutableStateOf<UploadedImage?>(null) }
    var isDeleting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        controller.fetchAllImages(
            onSuccess = {
                images = it
                isLoading = false
            },
            onFailure = {
                isLoading = false
            }
        )
    }

    AppPage(
        title = "Media Moderation",
        subtitle = "Review and remove uploaded images",
        onMenu = if (onBack == null) onMenu else null,
        onBack = onBack
    ) {
        when {
            isLoading -> LoadingRow()
            images.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("No images found", color = MutedText) }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(images, key = { it.id }) { image ->
                    ImageItemCard(image = image, onDeleteClick = { imageToDelete = image })
                }
            }
        }
    }

    // confirmation pop up
    imageToDelete?.let { targetImage ->
        ConfirmDangerDialog(
            title = "Delete image?",
            text = "This removes the photo from the app. This can't be undone.",
            confirmLabel = "Delete Image",
            busy = isDeleting,
            onDismiss = { imageToDelete = null },
            onConfirm = {
                isDeleting = true
                controller.removeImage(
                    image = targetImage,
                    onSuccess = {
                        images = images.filter { it.id != targetImage.id }
                        isDeleting = false
                        imageToDelete = null
                    },
                    onFailure = {
                        isDeleting = false
                        imageToDelete = null
                    }
                )
            }
        )
    }
}

@Composable
fun ImageItemCard(
    image: UploadedImage,
    onDeleteClick: () -> Unit
) {
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(image.imageUrl) {
        if (image.imageUrl.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    if (image.imageUrl.startsWith("http")) {
                        bitmap = BitmapFactory.decodeStream(URL(image.imageUrl).openStream())
                    } else if (image.imageUrl.length > 100) {
                        val bytes = Base64.decode(image.imageUrl.substringAfter(","), Base64.DEFAULT)
                        bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    AppCard(Modifier.fillMaxWidth(), contentPadding = 8.dp) {
        val imageModifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(8.dp))
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                modifier = imageModifier,
                contentScale = ContentScale.Crop
            )
        } else {
            Box(imageModifier.background(BlockedGrey), contentAlignment = Alignment.Center) {
                Text("No Image", color = MutedText, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(image.uploaderId, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Text("Image · ${image.id}", style = MaterialTheme.typography.labelSmall, color = MutedText, maxLines = 1)
        Text(formatLogTime(image.timestamp), style = MaterialTheme.typography.labelSmall, color = MutedText, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        DangerButton("Delete Image", onDeleteClick, Modifier.fillMaxWidth().height(36.dp))
    }
}
