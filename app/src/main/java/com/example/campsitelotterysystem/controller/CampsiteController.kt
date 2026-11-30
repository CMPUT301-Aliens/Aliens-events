package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.db.CampsiteDB
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Filter
import java.util.Calendar
import java.util.Date

/**
 * - to do : Generate a unique QR code for a campsite
 * Purpose : validates campsites details , associates a campsite to its owner and asks campsiteDB to save , read campsites.
 * Role : middlemen between the screen and campsiteDB.
 * Design pattern : Dependency Injection the campsiteDB is passed in through the constructor (tests can use fake database).
 * Outstanding issues : none
 */

class CampsiteController(private val campsiteDB: CampsiteDB = FirestoreCampsiteDB()) {

    /**
     * validates campsite details when registering a new campsite
     */
    fun validateCampsite(campsite: Campsite): List<String> {
        val errors = mutableListOf<String>()

        if (campsite.name.isBlank()) {
            errors.add("Campsite name cannot be blank.")
        }

        if (campsite.location.isBlank()) {
            errors.add("Campsite location cannot be blank.")
        }

        if (campsite.maximumOccupancy <= 0) {
            errors.add("Capacity must be greater than zero.")
        }

        if (campsite.pricePerNight < 0.0) {
            errors.add("Price per night cannot be negative.")
        }

        if (campsite.tags.isEmpty()) {
            errors.add("At least one tag required.")
        }


        val point = campsite.coordinates
        if (point != null) {
            if (point.latitude !in -90.0..90.0 ||
                point.longitude !in -180.0..180.0
            ) {
                errors.add("Map location is invalid.")
            }
        }

        return errors
    }


    fun registerCampsite(campsite: Campsite,
                         ownerId : String,
                         onSuccess: (String) -> Unit,
                         onInvalid : (List<String>) -> Unit,
                         onFailure: (Exception) -> Unit){

        val errors = validateCampsite(campsite)

        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }


        val newCampsite = campsite.copy(ownerId = ownerId, published = true)


        campsiteDB.addCampsite(newCampsite, onSuccess, onFailure)
    }

    /**
     * saves changes to an existing campsite. Keeps the same ID and owner.
     */
    fun updateCampsite(
        campsite: Campsite,
        onSuccess: () -> Unit,
        onInvalid: (List<String>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val errors = validateCampsite(campsite)

        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }

        campsiteDB.updateCampsite(campsite, onSuccess, onFailure)
    }

    /**
     * gets one campsite by its ID and sends null to onSuccess if it does not exist..
     */
    fun getCampsite(
        id: String,
        onSuccess: (Campsite?) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        campsiteDB.getCampsite(id, onSuccess, onFailure)
    }

    /**
     * get all campsites associated with an  owner.
     */
    fun getOwnerCampsites(
        ownerId: String,
        onSuccess: (List<Campsite>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        campsiteDB.getCampsitesByOwner(ownerId, onSuccess, onFailure)
    }

    fun removeCampsite(
        campsite: Campsite,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        campsiteDB.removeCampsite(campsite, onSuccess, onFailure)
    }

    /**
     * gets all campsites for all owners.
     */
    fun getAllCampsites(
        onSuccess: (List<Campsite>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        campsiteDB.getAllCampsites(onSuccess, onFailure)
    }

    // US 01.01.01 (#20): Search campsites
    fun searchCampsites(
        keyword: String,
        onSuccess: (List<Campsite>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        campsiteDB.getAllCampsites(
            onSuccess = { campsites ->
                val searchText = keyword.trim()
                val results = campsites.filter { campsite ->
                    searchText.isBlank() ||
                            campsite.name.contains(searchText, ignoreCase = true) ||
                            campsite.location.contains(searchText, ignoreCase = true) ||
                            campsite.tags.any { tag ->
                                tag.contains(searchText, ignoreCase = true)
                            }
                }
                onSuccess(results)
            },
            onFailure = onFailure
        )
    }

    /**
     * US 01.01.02 (#21): Returns the campsites that match the filter. Pure function, so it can be
     * tested without Firebase.
     * Location: contains the text, ignoring case. Guests: maximumOccupancy is at least the guests.
     * Dates: at least one availableDate falls inside the range (both end days included).
     */
    fun filterCampsites(campsites: List<Campsite>, filter: Filter): List<Campsite> =
        campsites.filter { c ->
            val locationOk = filter.location.isBlank() ||
                    c.location.contains(filter.location.trim(), ignoreCase = true)
            val guestsOk = filter.numberOfGuests <= 0 ||
                    c.maximumOccupancy >= filter.numberOfGuests
            val datesOk = filter.dateRange?.let { (start, end) ->
                val from = startOfDay(start)
                val until = Date(startOfDay(end).time + 24L * 60 * 60 * 1000)
                c.availableDates.any { !it.before(from) && it.before(until) }
            } ?: true
            locationOk && guestsOk && datesOk
        }

    private fun startOfDay(d: Date): Date = Calendar.getInstance().apply {
        time = d
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.time


    fun qrContentFor(campsiteId : String) : String = QR_PREFIX + campsiteId

    fun campsiteIdFromQr(scannedText : String) : String? = if (scannedText.startsWith(QR_PREFIX)) scannedText.removePrefix(QR_PREFIX).ifBlank {null} else null

    fun generateQrCode(campsite : Campsite, onSuccess : (Campsite) -> Unit, onFailure : (Exception) -> Unit) {
        if (campsite.id.isBlank()){
            onFailure(IllegalArgumentException("Save the campsite before generating a QR code."))
            return
        }
        if (campsite.qrCodeData.isNotBlank()){
            onSuccess(campsite)
            return
        }
        val updated = campsite.copy(qrCodeData = qrContentFor(campsite.id))
        campsiteDB.updateCampsite(updated, onSuccess = {onSuccess(updated)}, onFailure = onFailure)
    }
    companion object {
        const val QR_PREFIX = "campsitelottery://campsite/"
    }
}