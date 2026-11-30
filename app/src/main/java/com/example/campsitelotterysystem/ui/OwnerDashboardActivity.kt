package com.example.campsitelotterysystem.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.controller.ReservationController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.util.Date

/**
 * Purpose : The owner's home screen (US 02.03.01), listing all of their campsites.
 * Role : Loads the owner's campsites, plus each campsite's lottery and active bookings for the
 *        "Welcome" summary tiles. Each card links to edit, bookings calendar, lottery and QR code.
 * Outstanding issues : One lottery and one reservation query runs per campsite.
 * citation : https://loveandroid.medium.com/lazycolumn-in-jetpack-compose-617aa13a1fce for cards
 */
class OwnerDashboardActivity : ComponentActivity() {
    private var refreshKey by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val controller = CampsiteController(FirestoreCampsiteDB())
        val ownerId = getCurrentUserId(this)

        setContent {
            CampsiteLotterySystemTheme {
                OwnerDashboardScreen(controller, ownerId, refreshKey)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshKey++
    }
}

@Composable
fun OwnerDashboardScreen(controller: CampsiteController, ownerId: String, refreshKey: Int) {
    val context = LocalContext.current
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }
    val reservationController = remember { ReservationController() }
    val userDB = remember { FirestoreUserDB() }

    var campsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    var errorMessages by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var lotteries by remember { mutableStateOf<Map<String, Lottery?>>(emptyMap()) }
    var activeBookings by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    LaunchedEffect(ownerId) {
        userDB.getUserById(
            ownerId,
            onSuccess = { user -> ownerName = user?.name.orEmpty() },
            onFailure = {}
        )
    }

    LaunchedEffect(refreshKey) {
        controller.getOwnerCampsites(
            ownerId,
            onSuccess = { list ->
                campsites = list
                list.forEach { campsite ->
                    lotteryController.getLotteryForCampsite(
                        campsite.id,
                        onSuccess = { lottery -> lotteries = lotteries + (campsite.id to lottery) },
                        onFailure = {}
                    )
                    reservationController.getOwnerReservations(
                        ownerId, campsite.id,
                        onSuccess = { found -> activeBookings = activeBookings + (campsite.id to found.active.size) },
                        onFailure = {}
                    )
                }
            },
            onFailure = { errorMessages = "couldn't display campsites" }
        )
    }

    fun open(cls: Class<*>, extraKey: String? = null, id: String? = null) {
        val intent = Intent(context, cls)
        if (extraKey != null) intent.putExtra(extraKey, id)
        context.startActivity(intent)
    }

    val now = Date()
    val openLotteries = lotteries.values.filterNotNull().distinctBy { it.id }
        .filter { isRegistrationOpen(it, now) }
    val soonestClose = openLotteries.minByOrNull { it.registrationEndDate.time }

    AppPage(
        title = if (ownerName.isNotBlank()) "Welcome, ${ownerName.substringBefore(" ")}" else "My Campsites",
        subtitle = "Manage your listed campsites, active bookings, and lottery status from one place.",
        headerBottom = {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(campsites.count { it.published }.toString(), "Active campsites", Modifier.weight(1f),
                    caption = "${campsites.size} total")
                StatTile(openLotteries.size.toString(), "Active lotteries", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(activeBookings.values.sum().toString(), "Active bookings", Modifier.weight(1f))
                StatTile(
                    soonestClose?.let { getTimeUntilLotteryEnd(it.registrationEndDate) } ?: "—",
                    "Lottery closing", Modifier.weight(1f)
                )
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Your listed properties", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${campsites.size} campsites", style = MaterialTheme.typography.labelSmall, color = MutedText)
                }
                if (errorMessages.isNotEmpty()) Text(errorMessages, color = MaterialTheme.colorScheme.error)
                if (campsites.isEmpty() && errorMessages.isEmpty()) {
                    Text("you haven't registered any campsites yet ", color = MutedText)
                }
            }
            items(campsites, key = { it.id }) { campsite ->
                val lottery = lotteries[campsite.id]
                val bookings = activeBookings[campsite.id] ?: 0
                AppCard(Modifier.fillMaxWidth()) {
                    Row {
                        CampsiteThumb(campsite.promotionalImages.firstOrNull(), Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(campsite.name, style = MaterialTheme.typography.titleMedium)
                            Text(campsite.location, style = MaterialTheme.typography.bodySmall, color = MutedText)
                            Text("$${campsite.pricePerNight} / night · up to ${campsite.maximumOccupancy} guests",
                                style = MaterialTheme.typography.bodySmall, color = MutedText)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "● $bookings active booking${if (bookings == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandOrangeDark,
                            modifier = Modifier.weight(1f)
                        )
                        when {
                            !campsite.published -> StatusChip("Not published", BlockedGrey, MutedText)
                            lottery != null && isRegistrationOpen(lottery, now) -> StatusChip("Lottery open")
                            lottery != null -> StatusChip("Lottery ${lottery.status.ifBlank { "set" }}", BlockedGrey, MutedText)
                            else -> StatusChip("No lottery", BlockedGrey, MutedText)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    DarkButton("View / Edit Campsite", {
                        open(CampsiteEditActivity::class.java, CampsiteEditActivity.EXTRA_CAMPSITE_ID, campsite.id)
                    }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineOrangeButton("View Bookings Calendar", {
                            open(OwnerReservationsActivity::class.java, OwnerReservationsActivity.EXTRA_CAMPSITE_ID, campsite.id)
                        }, Modifier.weight(1f))
                        OutlineOrangeButton("Manage Lottery", {
                            open(LotteryEditActivity::class.java, LotteryEditActivity.EXTRA_CAMPSITE_ID, campsite.id)
                        }, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlineOrangeButton("Share Campsite / QR Code", {
                        open(QRCodeActivity::class.java, QRCodeActivity.EXTRA_CAMPSITE_ID, campsite.id)
                    }, Modifier.fillMaxWidth())
                }
            }
        }

        Surface(color = CreamBackground) {
            DarkButton(
                "+ Register New Campsite",
                { open(CampsiteEditActivity::class.java) },
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
            )
        }
    }
}

/** True while entrants can still join the lottery's waitlist. */
fun isRegistrationOpen(lottery: Lottery, now: Date): Boolean =
    !now.before(lottery.registrationStartDate) && now.before(lottery.registrationEndDate)

/** Small rounded campsite picture; shows a grey box when there is no image. Handles base64 and links. */
@Composable
fun CampsiteThumb(data: String?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    val bitmap = remember(data) { if (data != null && !data.startsWith("http")) base64ToBitmap(data) else null }
    when {
        bitmap != null -> Image(bitmap.asImageBitmap(), null, modifier.clip(shape), contentScale = ContentScale.Crop)
        !data.isNullOrBlank() -> coil.compose.AsyncImage(
            model = data, contentDescription = null,
            modifier = modifier.clip(shape), contentScale = ContentScale.Crop
        )
        else -> Box(modifier.clip(shape).background(BlockedGrey))
    }
}
