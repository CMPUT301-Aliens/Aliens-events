package com.example.campsitelotterysystem.db

import com.example.campsitelotterysystem.model.Reservation

/**
 * Purpose : Database interface and Firestore implementation for campsite reservations.
 * Role : Persists, updates, and retrieves Reservation documents in the "reservations" Firestore collection.
 * Outstanding issues : none
 */
interface ReservationDB {
    fun addReservation(
        reservation: Reservation,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    )
    fun getReservationsByEntrant(
        entrantId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    )
    fun getReservationsByOwner(
        ownerId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    )
    fun getReservationByEntrant(
        userId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    )
    fun getReservationByOwner(
        ownerId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    )
    fun getReservationBookedDates(
        campsiteId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    )
    fun updateReservationStatus(
        reservation: Reservation,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    )
    fun getReservation(
        id: String,
        onSuccess: (Reservation?) -> Unit,
        onFailure: (Exception) -> Unit
    )
}

class FirestoreReservationDB : ReservationDB {

    private val collection = DBConnector.db.collection("reservations")

    override fun addReservation(
        reservation: Reservation,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val docRef = if (reservation.id.isNotBlank()) {
            collection.document(reservation.id)
        } else {
            collection.document()
        }
        val toSave = reservation.copy(id = docRef.id)
        docRef.set(toSave)
            .addOnSuccessListener { onSuccess(docRef.id) }
            .addOnFailureListener { onFailure(it) }
    }

    override fun getReservationsByEntrant(
        entrantId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        collection.whereEqualTo("entrantId", entrantId)
            .get()
            .addOnSuccessListener { snapshot ->
                onSuccess(snapshot.toObjects(Reservation::class.java))
            }
            .addOnFailureListener { onFailure(it) }
    }

    override fun getReservationsByOwner(
        ownerId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        collection.whereEqualTo("ownerId", ownerId)
            .get()
            .addOnSuccessListener { snapshot ->
                onSuccess(snapshot.toObjects(Reservation::class.java))
            }
            .addOnFailureListener { onFailure(it) }
    }

    override fun getReservationByEntrant(
        userId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    ) = getReservationsByEntrant(userId, onSuccess, onFailure)

    override fun getReservationByOwner(
        ownerId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    ) = getReservationsByOwner(ownerId, onSuccess, onFailure)

    override fun getReservationBookedDates(
        campsiteId: String,
        onSuccess: (List<Reservation>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        collection.whereEqualTo("campsiteId", campsiteId)
            .whereEqualTo("status", "active")
            .get()
            .addOnSuccessListener { documents ->
                onSuccess(documents.toObjects(Reservation::class.java))
            }
            .addOnFailureListener { onFailure(it) }
    }

    override fun updateReservationStatus(
        reservation: Reservation,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        collection.document(reservation.id)
            .update(
                mapOf(
                    "status" to reservation.status,
                    "refunded" to reservation.refunded,
                    "refundStatus" to if (reservation.refunded) "refunded" else reservation.refundStatus
                )
            )
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    override fun getReservation(
        id: String,
        onSuccess: (Reservation?) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        collection.document(id)
            .get()
            .addOnSuccessListener { document ->
                onSuccess(document.toObject(Reservation::class.java))
            }
            .addOnFailureListener { onFailure(it) }
    }
}