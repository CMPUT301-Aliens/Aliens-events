package com.example.campsitelotterysystem.db

import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Reservation

/**
 *
 */


interface ReservationDB {

    fun addReservation(reservation : Reservation, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit)

    fun getReservationByOwner(ownerId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit)

    fun getReservationBookedDates(campsiteId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit)

    fun updateReservationStatus(reservation : Reservation, onSuccess: () -> Unit, onFailure: (Exception) -> Unit)

    fun getReservationByEntrant(userId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit)

    fun getReservation(id: String, onSuccess : (Reservation?) -> Unit, onFailure: (Exception) -> Unit)

}


class FirestoreReservationDB : ReservationDB {

    private val reservations = DBConnector.db.collection("reservations")

    override fun addReservation(reservation : Reservation, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit){

        val document = reservations.document()
        document.set(reservation.copy(id = document.id))
            .addOnSuccessListener {
                onSuccess(document.id)
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }


    override fun getReservationByOwner(ownerId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit){
        reservations.whereEqualTo("ownerId", ownerId).get()
            .addOnSuccessListener { documents ->
                onSuccess(
                    documents.toObjects(Reservation::class.java)
                )
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }

    override fun getReservationBookedDates(campsiteId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit){
        reservations.whereEqualTo("campsiteId", campsiteId)
            .whereEqualTo("status", "active")
            .get()
            .addOnSuccessListener { documents ->
                onSuccess(
                    documents.toObjects(Reservation::class.java)
                )
            }
            .addOnFailureListener {
                onFailure(it)
            }

    }


    override fun updateReservationStatus(reservation : Reservation, onSuccess: () -> Unit, onFailure: (Exception) -> Unit){
        reservations.document(reservation.id)
            .update(mapOf("status" to reservation.status, "refunded" to reservation.refunded ))
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }

    override  fun getReservationByEntrant(userId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit){
        reservations.whereEqualTo("entrantId", userId).get()
            .addOnSuccessListener { documents ->
                onSuccess(
                    documents.toObjects(Reservation::class.java)
                )
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }

    override fun getReservation(id: String, onSuccess : (Reservation?) -> Unit, onFailure: (Exception) -> Unit){
        reservations.document(id).get()
            .addOnSuccessListener { documents ->
                onSuccess(
                    documents.toObject(Reservation::class.java)
                )
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }
}