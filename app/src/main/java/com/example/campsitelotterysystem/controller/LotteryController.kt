package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.db.LotteryDB
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.model.User
import kotlin.random.Random
import java.util.Date
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.model.Campsite
/**
 * Purpose: Checks, saves, and finds lotteries, gets the entrants on a waitlist, draws the winners (#35),
 * checks and builds waitlist notifications (#43), finds which campsites are already in a lottery (#16),
 * saves owners' edits (#33), checks the waitlist capacity (#34), checks when winners can book (#18),
 * and finds other owners' campsites and builds invites for pooled lotteries (#111).
 * Role: Sits between the lottery screens and LotteryDB and UserDB. Invalid lotteries are never saved.
 * Outstanding issues: There is no server, so the draw runs when a screen calls drawIfReady after registration ends.
 * Nothing sets a lottery to "closed" yet, so after the draw its campsites can't be put in a new lottery.
 */
class LotteryController(private val lotteryDB: LotteryDB, private val userDB: UserDB)  {
    /** Returns a list of problems with the lottery, or an empty list if it is valid. */
    fun validateLottery(lottery: Lottery): List<String> {
        val errors = mutableListOf<String>()

        if (lottery.campsiteIds.isEmpty()) {
            errors.add("Choose at least one campsite.")
        }

        if (!lottery.registrationEndDate.after(lottery.registrationStartDate)) {
            errors.add("Registration end must be after registration start.")
        }

        if (lottery.numberOfWinners <= 0) {
            errors.add("Number of winners must be greater than zero.")
        }
        if (!lottery.bookingStartDate.after(lottery.registrationEndDate)) {
            errors.add("Booking start must be after registration end.")
        }
        if (!lottery.bookingEndDate.after(lottery.bookingStartDate)) {

            errors.add("Booking end must be after booking start.")
        }
        val capacity = lottery.waitlistCapacity
        if (capacity != null && capacity <= 0) {
            errors.add("Waitlist capacity must be greater than zero.")
        }



        return errors
    }

    /** Saves a new lottery if it is valid. Otherwise, sends the problems to onInvalid. */
    fun createLotteryListing(
        lottery: Lottery,
        onSuccess: (String) -> Unit,
        onInvalid: (List<String>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val errors = validateLottery(lottery)

        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }

        lotteryDB.addLottery(lottery, onSuccess, onFailure)
    }

    /** Saves changes to an existing lottery if it is valid and has an ID. Otherwise, sends the problems to onInvalid. */
    fun updateLotteryListing(
        lottery: Lottery,
        onSuccess: () -> Unit,
        onInvalid: (List<String>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        val errors = validateLottery(lottery).toMutableList()
        if (lottery.id.isBlank()) {
            errors.add("This lottery has no ID.")
        }
        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }

        lotteryDB.updateLottery(lottery, onSuccess, onFailure)


    }

    /**
     * Saves an owner's changes to a lottery that already exists (#33).
     * Only the campsites, dates, number of winners, and waitlist capacity (#34) change. The ID, owner, waiting list,
     * and winners stay the same. Edits are only allowed until registration ends, and the new
     * registration end can't be in the past.
     * Sends the saved lottery to onSuccess, or the problems to onInvalid.
     */
    fun editLotteryListing(
        saved: Lottery,
        changes: Lottery,
        now: Date,
        onSuccess: (Lottery) -> Unit,
        onInvalid: (List<String>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (!saved.canBeEdited(now)) {
            onInvalid(listOf("This lottery can't be changed after registration ends."))
            return
        }
        val updated = saved.copy(
            campsiteIds = changes.campsiteIds,
            registrationStartDate = changes.registrationStartDate,
            registrationEndDate = changes.registrationEndDate,
            bookingStartDate = changes.bookingStartDate,
            bookingEndDate = changes.bookingEndDate,
            numberOfWinners = changes.numberOfWinners,
            waitlistCapacity = changes.waitlistCapacity
        )
        val errors = validateLottery(updated).toMutableList()
        if (updated.registrationEndDate.before(now)) {
            errors.add("Registration end can't be in the past.")
        }
        val capacity = updated.waitlistCapacity
        if (capacity != null && capacity > 0 && capacity < saved.waitingList.size) {
            errors.add("Waitlist capacity can't be less than the number of people already on the waitlist (${saved.waitingList.size}).")
        }
        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }
        lotteryDB.updateLotteryDetails(updated, onSuccess = { onSuccess(updated) }, onFailure = onFailure)
    }
    /** Finds the campsite's current lottery, or null if it has none. */
    fun getLotteryForCampsite(campsiteId: String, onSuccess: (Lottery?) -> Unit, onFailure: (Exception) -> Unit)
    {
        lotteryDB.getLotteryForCampsite(campsiteId, onSuccess, onFailure)


    }
    /** Gets the users on the lottery's waitlist, in the order they joined. An entrant with no profile comes back with only their device ID. */
    fun getWaitlistEntrants(lottery: Lottery, onSuccess: (List<User>) -> Unit, onFailure: (Exception) -> Unit) {
        getUsers(lottery.waitingList, onSuccess, onFailure)
    }

    /**
     * Gets the users with the given IDs, in the same order (#43, #111).
     * A user with no profile comes back with only their device ID.
     */
    fun getUsers(ids: List<String>, onSuccess: (List<User>) -> Unit, onFailure: (Exception) -> Unit) {
        if (ids.isEmpty()) {
            onSuccess(emptyList())
            return
        }
        val found = mutableMapOf<String, User>()
        var processedCount = 0

        ids.forEach { id ->
            userDB.getUserById(
                id,
                onSuccess = { user ->

                    found[id] = user ?: User(deviceId = id)
                    processedCount++
                    if (processedCount == ids.size) {
                        onSuccess(ids.map { found[it]!! })}
                },
                onFailure = { onFailure(it) }
            )
        }
    }
    /**
     * Picks up to numberOfWinners different entrants from the waiting list at random.
     * If there are fewer entrants than winners, everyone on the list wins.
     */
    fun pickWinners(waitingList: List<String>, numberOfWinners: Int, random: Random = Random.Default): List<String> {
        if (numberOfWinners <= 0) return emptyList()
        return waitingList.distinct().shuffled(random).take(numberOfWinners)
    }
    /**
     * Runs the draw (#35) if registration has ended and it hasn't run yet.
     * Saves the winners and sets status to "drawn", then sends back the drawn lottery.
     * If it isn't time yet, sends back the lottery unchanged.
     */
    fun drawIfReady(lottery: Lottery, now: Date, onSuccess: (Lottery) -> Unit, onFailure: (Exception) -> Unit) {
        if (!lottery.isReadyToDraw(now)) {
            onSuccess(lottery)
            return
        }
        val drawn = lottery.copy(
            winners = pickWinners(lottery.waitingList, lottery.numberOfWinners),
            status = "drawn"
        )
        lotteryDB.updateLottery(drawn, onSuccess = { onSuccess(drawn) }, onFailure = onFailure)
    }

    /**
     * Checks a waitlist message before the owner sends it (#43).
     * Returns a list of problems, or an empty list if it can be sent.
     */
    fun validateWaitlistMessage(
        lottery: Lottery,
        message: String,
        recipientIds: List<String>
    ): List<String> {
        val errors = mutableListOf<String>()
        if (message.isBlank()) {
            errors.add("Message cannot be blank.")
        }
        if (recipientIds.isEmpty()) {
            errors.add("Select at least one entrant.")
        }
        if (recipientIds.any { it !in lottery.waitingList }) {
            errors.add("Only entrants on the waitlist can be notified.")
        }
        return errors
    }

    /**
     * Builds the notification the owner sends to the chosen waitlist entrants (#43).
     * The time is passed in so tests can use a fixed date.
     */
    fun buildWaitlistNotification(
        lottery: Lottery,
        senderId: String,
        recipientIds: List<String>,
        message: String,
        now: Date
    ): Notification {
        return Notification(
            timestamp = now,
            senderId = senderId,
            recipientIds = recipientIds.distinct(),
            messageContent = message.trim(),
            type = "waitlist_message",
            lotteryId = lottery.id
        )
    }

    /*returns array of lotteries with user in waitlist*/
    fun getLotteriesWithUserInWaitlist(
        userId: String,
        onSuccess: (List<Lottery>) -> Unit,
        onFailure: (Exception) -> Unit = {}
    ) {
        lotteryDB.getLotteriesWithUserInWaitlist(userId, onSuccess, onFailure)
    }

    /**
     * Finds which of the given campsites are already in an active lottery (#16).
     * Sends back their IDs, so the form can stop the owner from adding them to a second lottery.
     */
    fun findCampsitesInALottery(
        campsiteIds: List<String>,
        onSuccess: (Set<String>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (campsiteIds.isEmpty()) {
            onSuccess(emptySet())
            return
        }
        val taken = mutableSetOf<String>()
        var checked = 0
        var failed = false
        campsiteIds.forEach { id ->
            lotteryDB.getLotteryForCampsite(
                id,
                onSuccess = { lottery ->
                    if (lottery != null) taken.add(id)
                    checked++
                    if (checked == campsiteIds.size && !failed) onSuccess(taken)
                },
                onFailure = { error ->
                    if (!failed) {
                        failed = true
                        onFailure(error)
                    }
                }
            )
        }
    }

    /**
     * Turns a lottery's campsite IDs into campsite names for the screen (#16).
     * Shows the ID instead if a campsite's name isn't known.
     */
    fun campsiteNames(campsiteIds: List<String>, campsites: List<Campsite>): List<String> {
        return campsiteIds.map { id -> campsites.firstOrNull { it.id == id }?.name ?: id }
    }

    /**
     * Picks out the campsites that belong to other owners (#111),
     * so the owner can add them to a pooled lottery.
     * Campsites with no ID are left out, because they can't be saved in a lottery.
     */
    fun otherOwnersCampsites(allCampsites: List<Campsite>, ownerId: String): List<Campsite> {
        return allCampsites.filter { it.id.isNotBlank() && it.ownerId != ownerId }
    }

    /**
     * Turns a lottery's campsite IDs into names for the summary (#111).
     * Campsites from other owners are marked, so the owner can see who else is in a pooled lottery.
     * Shows the ID instead if a campsite isn't known.
     */
    fun pooledCampsiteNames(campsiteIds: List<String>, campsites: List<Campsite>, ownerId: String): List<String> {
        return campsiteIds.map { id ->
            val campsite = campsites.firstOrNull { it.id == id }
            when {
                campsite == null -> id
                campsite.ownerId != ownerId -> "${campsite.name} (another owner)"
                else -> campsite.name
            }
        }
    }

    /**
     * Builds the invite for other owners whose campsites were just added to a pooled lottery (#111).
     * Campsites that were already in the lottery are left out, so saving again doesn't invite anyone twice.
     * Sends back null if no other owner's campsite was added.
     */
    fun buildPoolInvite(
        lottery: Lottery,
        previousCampsiteIds: List<String>,
        campsites: List<Campsite>,
        senderId: String,
        now: Date
    ): Notification? {
        val added = campsites.filter {
            it.id in lottery.campsiteIds && it.id !in previousCampsiteIds && it.ownerId != senderId
        }
        if (added.isEmpty()) return null
        return Notification(
            timestamp = now,
            senderId = senderId,
            recipientIds = added.map { it.ownerId }.distinct(),
            messageContent = "Campsites added to a pooled lottery: ${added.joinToString(", ") { it.name }}. " +
                    "Open Manage Lottery on your campsite to see the details.",
            type = "pooled_lottery_invite",
            lotteryId = lottery.id
        )
    }

    /**
     * Checks whether an entrant can confirm a reservation from this lottery right now (#18).
     * Only winners can book, and only while the booking period is open.
     * Returns a list of problems, or an empty list if they can book.
     */
    fun validateBookingConfirmation(lottery: Lottery, entrantId: String, now: Date): List<String> {
        if (entrantId !in lottery.winners) {
            return listOf("Only lottery winners can confirm a reservation.")
        }
        if (now.before(lottery.bookingStartDate)) {
            return listOf("The booking period hasn't started yet.")
        }
        if (!lottery.isBookingOpen(now)) {
            return listOf("The booking period has ended.")
        }
        return emptyList()
    }



    fun removeUserFromWaitlists(userId: String, onSuccess: () -> Unit = {}, onFailure: (Exception) -> Unit = {}) {
        lotteryDB.getLotteriesWithUserInWaitlist(userId, onSuccess = { userLotteries ->
            if (userLotteries.isEmpty()) {
                onSuccess()
                return@getLotteriesWithUserInWaitlist
            }
            var processedCount = 0
            userLotteries.forEach { lottery ->
                // Create a new list without the deleted user's ID
                val updatedWaitlist = lottery.waitingList.filter { it != userId }
                val updatedLottery = lottery.copy(waitingList = updatedWaitlist)
                // Save the updated lottery back to Datbase
                lotteryDB.updateLottery(updatedLottery, onSuccess = {
                    processedCount++
                    if (processedCount == userLotteries.size) onSuccess()
                }, onFailure = {
                    onFailure(it)
                })
            }
        }, onFailure = {
            onFailure(it)
        })
    }
    /**
     * US 01.01.06: Adds an entrant's deviceID to a lottery's waiting list if open and not full
     */
    fun joinWaitingList(
        userId: String,
        lottery: Lottery,
        now: Date = Date(),
        onSuccess: () -> Unit,
        onInvalid: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (userId.isBlank()) {
            onInvalid("Unable to identify user.")
            return
        }
        if (!lottery.isRegistrationOpen(now)) {
            onInvalid("Registration for this lottery is not currently open.")
            return
        }
        if (lottery.waitingList.contains(userId)) {
            onInvalid("You are already on the waiting list for this lottery.")
            return
        }
        val capacity = lottery.waitlistCapacity
        if (capacity != null && lottery.waitingList.size >= capacity) {
            onInvalid("This lottery's waiting list is full.")
            return
        }

        lotteryDB.addUserToLottery(userId = userId,
            lottery = lottery,
            onSuccess = { onSuccess() },
            onFailure = onFailure)

    }

    /**
     * Allows an entrant to leave a lottery's waiting list from details screen
     */
    fun leaveWaitingList(
        userId: String,
        lottery: Lottery,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        lotteryDB.removeUserFromLottery(
            userId = userId,
            lottery = lottery,
            onSuccess = { onSuccess() },
            onFailure = onFailure
        )
    }

    /**
     *Allows access to lottery object from its id
     */
    fun getLotteryById(
        lotteryId: String,
        onSuccess: (Lottery?) -> Unit,
        onFailure: (Exception) -> Unit
    ){
        lotteryDB.getLotteryById(lotteryId, onSuccess, onFailure)
    }


}