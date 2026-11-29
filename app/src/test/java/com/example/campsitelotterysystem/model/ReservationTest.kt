package com.example.campsitelotterysystem.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReservationTest {
    @Test
    fun newReservationIsActiveAndNotRefunded(){
        val reservation = Reservation()
        assertEquals("active", reservation.status)
        assertFalse(reservation.refunded)
        assertFalse(reservation.acceptedRules)
    }

    @Test
    fun copyKeepsTheIdWhenStatusChanges(){
        val rejected = Reservation(id = "res-1").copy(status = "rejected", refunded = true)
        assertEquals("res-1", rejected.id)
        assertEquals("rejected", rejected.status)


    }
}