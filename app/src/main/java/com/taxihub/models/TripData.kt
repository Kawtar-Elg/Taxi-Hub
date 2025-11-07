package com.taxihub.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class TripData(
    val distance: Float = 0f,
    val timeInMinutes: Long = 0,
    val totalFare: Double = 0.0,
    val baseFare: Double = 2.5,
    val distanceFare: Double = 0.0,
    val timeFare: Double = 0.0,
    val startTime: Long = 0,
    val endTime: Long = 0
) : Parcelable {
    
    companion object {
        const val BASE_FARE = 2.5
        const val FARE_PER_KM = 1.5
        const val FARE_PER_MINUTE = 0.5
    }
    
    fun calculateFare(): TripData {
        val distanceFareCalculated = distance * FARE_PER_KM
        val timeFareCalculated = timeInMinutes * FARE_PER_MINUTE
        val totalFareCalculated = BASE_FARE + distanceFareCalculated + timeFareCalculated
        
        return this.copy(
            distanceFare = distanceFareCalculated,
            timeFare = timeFareCalculated,
            totalFare = totalFareCalculated
        )
    }
}
