package com.example.campsitelotterysystem.model

import java.util.Date

/**
 * Purpose : Data model representing a campsite reservation made by an entrant (US 01.05.01).
 * Role : Stored in Firestore and used across confirmation popups, lottery win claims, and owner/entrant reservation lists.
 * Outstanding issues : none
 */
data class Reservation(
    val id: String = "",
    val entrantId: String = "",
    val ownerId: String = "",
    val campsiteId: String = "",
    val lotteryId: String = "",
    val campsiteName: String = "",
    val campsiteLocation: String = "",
    val checkIn: Date = Date(),
    val checkOut: Date = Date(),
    val reservedDates: List<Date> = emptyList(),
    val numberOfGuests: Int = 1,
    val totalCost: Double = 0.0,
    val status: String = "active", // "active", "past", "cancelled", "rejected"
    val rulesAccepted: Boolean = false,
    val acceptedRules: Boolean = false,
    val refundStatus: String = "none", // "none", "pending", "refunded"
    val refunded: Boolean = false,
    val createdAt: Date = Date()
)