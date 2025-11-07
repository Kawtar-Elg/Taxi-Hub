package com.taxihub.services

import android.app.*
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.taxihub.MainActivity
import com.taxihub.R

/**
 * Service de suivi de localisation en arrière-plan
 * Suit la position GPS du chauffeur pendant une course active
 */
class LocationTrackingService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private var isTracking = false

    companion object {
        const val ACTION_START_TRACKING = "com.taxihub.START_TRACKING"
        const val ACTION_STOP_TRACKING = "com.taxihub.STOP_TRACKING"
        const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "taxihub_tracking_channel"
        private const val CHANNEL_NAME = "TaxiHub Location Tracking"
        
        /**
         * Démarre le service de tracking
         */
        fun startTracking(context: Context) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                action = ACTION_START_TRACKING
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        
        /**
         * Arrête le service de tracking
         */
        fun stopTracking(context: Context) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_TRACKING -> startLocationTracking()
            ACTION_STOP_TRACKING -> stopLocationTracking()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Crée le canal de notification pour Android O+
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notification pour le suivi de localisation en cours"
                setShowBadge(false)
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Crée la notification pour le service foreground
     */
    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_tracking_title))
            .setContentText("Suivi de la course en cours...")
            .setSmallIcon(R.drawable.ic_taxi)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    /**
     * Démarre le suivi de localisation
     */
    private fun startLocationTracking() {
        if (isTracking) return
        
        // Démarre en mode foreground
        startForeground(NOTIFICATION_ID, createNotification())
        
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            5000L // Mise à jour toutes les 5 secondes
        ).apply {
            setMinUpdateIntervalMillis(3000L) // Minimum 3 secondes
            setWaitForAccurateLocation(true)
        }.build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    handleLocationUpdate(location)
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            isTracking = true
        } catch (e: SecurityException) {
            e.printStackTrace()
            stopSelf()
        }
    }

    /**
     * Arrête le suivi de localisation
     */
    private fun stopLocationTracking() {
        if (!isTracking) return
        
        fusedLocationClient.removeLocationUpdates(locationCallback)
        isTracking = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * Gère les mises à jour de localisation
     */
    private fun handleLocationUpdate(location: Location) {
        // Broadcaster la nouvelle position à l'activité
        val intent = Intent("com.taxihub.LOCATION_UPDATE").apply {
            putExtra("latitude", location.latitude)
            putExtra("longitude", location.longitude)
            putExtra("accuracy", location.accuracy)
            putExtra("speed", location.speed)
        }
        sendBroadcast(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isTracking) {
            stopLocationTracking()
        }
    }
}
