package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Filter
import java.util.Calendar

/**
 * Purpose : WOW factor, Match Score. Ranks campsites by how well they fit the entrant's filters.
 * Role : Used by CampsiteSearchScreen. Campsites are ranked, not removed.
 * Outstanding issues : None. A blank filter gives full points for that part.
 * Score out of 100: location 35, guests 25, dates 25 (share of the days available), rating 15.
 */
class MatchScoreCalculator(private val rules: BookingRules = BookingRules()) {

    /** Returns the match score (0 to 100) of [campsite] for [filter]. */
    fun score(campsite: Campsite, filter: Filter): Int {
        val location = if (filter.location.isBlank() ||
            campsite.location.contains(filter.location.trim(), ignoreCase = true)) 35.0 else 0.0
        val guests = if (filter.numberOfGuests <= 0 ||
            campsite.maximumOccupancy >= filter.numberOfGuests) 25.0 else 0.0
        val dates = 25.0 * dateCoverage(campsite, filter)
        val rating = 15.0 * (campsite.averageRating / 5.0).coerceIn(0.0, 1.0)
        return Math.round(location + guests + dates + rating).toInt()
    }

    /** Returns campsites with their scores, best match first. */
    fun rank(campsites: List<Campsite>, filter: Filter): List<Pair<Campsite, Int>> =
        campsites.map { it to score(it, filter) }.sortedByDescending { it.second }

    /** Share (0.0 to 1.0) of the filter's days that the campsite has available. */
    private fun dateCoverage(campsite: Campsite, filter: Filter): Double {
        val range = filter.dateRange ?: return 1.0
        val available = campsite.availableDates.map { rules.dayStart(it) }.toSet()
        val cal = Calendar.getInstance().apply { time = rules.dayStart(range.first) }
        val last = rules.dayStart(range.second)
        var total = 0
        var covered = 0
        while (!cal.time.after(last)) {
            total++
            if (cal.time in available) covered++
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return if (total == 0) 1.0 else covered.toDouble() / total
    }
}