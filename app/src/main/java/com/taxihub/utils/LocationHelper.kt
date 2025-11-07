package com.taxihub.utils

import android.location.Location

object LocationHelper {
    
    fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        return results[0] / 1000
    }
    
    fun calculateTimeInMinutes(startTimeMillis: Long): Long {
        val currentTime = System.currentTimeMillis()
        return (currentTime - startTimeMillis) / 60000
    }
    
    fun formatDistance(distanceKm: Float): String {
        return String.format("%.2f", distanceKm)
    }
    
    fun formatFare(fare: Double): String {
        return String.format("%.2f", fare)
    }
    
    fun formatTime(minutes: Long): String {
        return if (minutes < 60) {
            "$minutes"
        } else {
            val hours = minutes / 60
            val mins = minutes % 60
            "${hours}h ${mins}m"
        }
    }
}
