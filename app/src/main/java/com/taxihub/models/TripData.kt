package com.taxihub.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class TripData(
    val distance: Float = 0f,           // in kilometers
    val timeInMinutes: Long = 0,
    val totalFare: Double = 0.0,
    val baseFare: Double = 0.0,
    val distanceFare: Double = 0.0,
    val timeFare: Double = 0.0,
    val startTime: Long = 0,
    val endTime: Long = 0
) : Parcelable {

    /**
     * Calculates the fare using provided tariff rates.
     * This makes the class flexible for different pricing schemes.
     */
    fun calculateFare(
        baseFare: Double = 2.50,
        ratePerKm: Double = 7.00,
        ratePerMinute: Double = 1.50
    ): TripData {
        val distanceFareCalculated = distance * ratePerKm
        val timeFareCalculated = timeInMinutes * ratePerMinute
        val totalFareCalculated = baseFare + distanceFareCalculated + timeFareCalculated

        return this.copy(
            baseFare = baseFare,
            distanceFare = distanceFareCalculated,
            timeFare = timeFareCalculated,
            totalFare = totalFareCalculated
        )
    }
}