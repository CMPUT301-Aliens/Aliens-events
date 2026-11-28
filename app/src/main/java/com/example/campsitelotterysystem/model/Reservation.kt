package com.example.campsitelotterysystem.model

import java.util.Date

/**
 * collab : user , campsite
 * - entrant who made reservation
 * - keeps the reserved campsite
 * - keeps the reserved dates
 * - keeps the number of guests
 * - keeps the reservation status(active, past, cancelled)
 * - keeps if entrant accepted the campsite rules or not
 * - keeps the refund status
 */


data class Reservation(
    val id : String = "",
    val entrantId : String = "",
    val campsiteId : String = "",
    val ownerId : String = "",
    val lotteryId : String = "",
    val checkIn : Date = Date(),
    val checkOut : Date = Date(),
    val numberOfGuests : Int = 1,
    val status: String = "active",
    val acceptedRules: Boolean = false,
    val refunded : Boolean = false,
    val createdAt: Date = Date()
    )
