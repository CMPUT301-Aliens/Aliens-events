package com.example.campsitelotterysystem.db

import com.google.firebase.firestore.FieldValue

/**
 * Purpose : Changes a lottery's winners when a winner declines (#52).
 * Role : Used by WinController. Touches only the winners and waitingList fields.
 * Outstanding issues : None
 */
interface WinnerDB {
    fun removeWinner(lotteryId: String, entrantId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit)
    fun addWinner(lotteryId: String, entrantId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit)
}

class FirestoreWinnerDB : WinnerDB {
    private val lotteries = DBConnector.db.collection("lotteries")

    /** Removes the entrant from the winners and the waiting list. */
    override fun removeWinner(lotteryId: String, entrantId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
        lotteries.document(lotteryId).update(
            "winners", FieldValue.arrayRemove(entrantId),
            "waitingList", FieldValue.arrayRemove(entrantId)
        ).addOnSuccessListener { onSuccess() }.addOnFailureListener { onFailure(it) }
    }

    /** Adds one entrant to the winners. */
    override fun addWinner(lotteryId: String, entrantId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
        lotteries.document(lotteryId).update("winners", FieldValue.arrayUnion(entrantId))
            .addOnSuccessListener { onSuccess() }.addOnFailureListener { onFailure(it) }
    }
}