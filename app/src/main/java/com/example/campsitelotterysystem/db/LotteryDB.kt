package com.example.campsitelotterysystem.db

import com.example.campsitelotterysystem.model.Lottery
import com.google.firebase.firestore.FieldValue

/**
 * Purpose: Saves, finds, and removes lotteries in Firestore.
 * Role: LotteryController uses the LotteryDB interface, so tests can use a fake database.
 * FirestoreLotteryDB is the real version and uses DBConnector.
 * Outstanding issues: None
 */
interface LotteryDB {
    /** Saves a new lottery with a new Firestore ID, then sends that ID to onSuccess. */
    fun addLottery(lottery: Lottery, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit)
    /** Replaces the whole saved lottery, including the waiting list and winners. Used by the draw (#35). */
    fun updateLottery(lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit)

    /**
     * Saves only the details an owner can edit: campsites, dates, number of winners, and waitlist capacity (#33, #34).
     * It never touches the waiting list, winners, or status, so nobody who joins while the
     * owner is editing gets removed.
     */
    fun updateLotteryDetails(lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit)
    fun removeAllLotteriesByOwner(ownerId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit)
    fun getLotteriesWithUserInWaitlist(userId: String, onSuccess: (List<Lottery>) -> Unit, onFailure: (Exception) -> Unit)


    fun getLotteryForCampsite(
        campsiteId: String,
        onSuccess: (Lottery?) -> Unit,
        onFailure: (Exception) -> Unit
    )

    fun addUserToLottery(
        userId: String,
        lottery: Lottery,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    )

    fun removeUserFromLottery(
        userId: String,
        lottery: Lottery,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    )

    fun getLotteryById(
        lotteryId: String,
        onSuccess: (Lottery?) -> Unit,
        onFailure: (Exception) -> Unit
    )
    /** Finds the lottery that includes this campsite and isn't closed, or sends null if there is none. */
    fun getLotteryForCampsite(campsiteId: String, onSuccess: (Lottery?) -> Unit, onFailure: (Exception) -> Unit)
}

class FirestoreLotteryDB : LotteryDB {
    private val lotteries = DBConnector.db.collection("lotteries")

    override fun addLottery(
        lottery: Lottery,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val document = lotteries.document()
        document.set(lottery.copy(id = document.id))
            .addOnSuccessListener { onSuccess(document.id) }
            .addOnFailureListener { onFailure(it) }
    }

    override fun updateLottery(
        lottery: Lottery,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        lotteries.document(lottery.id).set(lottery)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    override fun updateLotteryDetails(
        lottery: Lottery,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        lotteries.document(lottery.id).update(
            mapOf(
                "campsiteIds" to lottery.campsiteIds,
                "registrationStartDate" to lottery.registrationStartDate,
                "registrationEndDate" to lottery.registrationEndDate,
                "bookingStartDate" to lottery.bookingStartDate,
                "bookingEndDate" to lottery.bookingEndDate,
                "numberOfWinners" to lottery.numberOfWinners,
                "waitlistCapacity" to lottery.waitlistCapacity
            )
        )
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    override fun removeAllLotteriesByOwner(ownerId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
        lotteries.whereEqualTo("ownerId", ownerId).get()
            .addOnSuccessListener { documents ->
                if (documents.isEmpty) {
                    onSuccess()
                    return@addOnSuccessListener
                }
                val batch = DBConnector.db.batch()
                for (doc in documents) {
                    batch.delete(doc.reference)
                }
                batch.commit()
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { onFailure(it) }
            }
            .addOnFailureListener { onFailure(it) }
    }
    override fun getLotteriesWithUserInWaitlist(userId: String, onSuccess: (List<Lottery>) -> Unit, onFailure: (Exception) -> Unit) {
        lotteries.whereArrayContains("waitingList", userId).get()
            .addOnSuccessListener { documents -> onSuccess(documents.toObjects(Lottery::class.java)) }
            .addOnFailureListener { onFailure(it) }
    }
    override fun getLotteryForCampsite(campsiteId: String, onSuccess: (Lottery?) -> Unit, onFailure: (Exception) -> Unit) {
        lotteries.whereArrayContains("campsiteIds", campsiteId).get()
            .addOnSuccessListener { documents -> onSuccess(documents.toObjects(Lottery::class.java).firstOrNull { it.status != "closed" }) }
            .addOnFailureListener { onFailure(it) }

    }

    override fun addUserToLottery(userId: String, lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
        lotteries.document(lottery.id).update("waitingList", FieldValue.arrayUnion(userId))
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
    }

    override fun removeUserFromLottery(userId: String, lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit){
        lotteries.document(lottery.id).update("waitingList", FieldValue.arrayRemove(userId))
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onFailure(it) }
}

    override fun getLotteryById(lotteryId : String, onSuccess: (Lottery?) -> Unit, onFailure: (Exception) -> Unit) {
        lotteries.whereEqualTo("id", lotteryId).get()
            .addOnSuccessListener { documents -> onSuccess(documents.toObjects(Lottery::class.java).firstOrNull { it.id == lotteryId })  }
            .addOnFailureListener { onFailure(it) }

    }

}