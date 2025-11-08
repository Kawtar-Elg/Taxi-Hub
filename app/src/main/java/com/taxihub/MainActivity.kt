package com.taxihub

import android.Manifest
import android.content.Intent
import android.location.Location
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.location.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PolylineOptions
import com.taxihub.databinding.ActivityMainBinding
import com.taxihub.models.DriverInfo
import com.taxihub.models.TripData
import com.taxihub.utils.LocationHelper
import com.taxihub.utils.NotificationHelper
import pub.devrel.easypermissions.EasyPermissions

class MainActivity : AppCompatActivity(), OnMapReadyCallback, EasyPermissions.PermissionCallbacks {

    private lateinit var binding: ActivityMainBinding
    private lateinit var googleMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    
    private var isTripActive = false
    private var startTime: Long = 0
    private var totalDistance: Float = 0f
    private var lastLocation: Location? = null
    
    private val updateHandler = Handler(Looper.getMainLooper())
    private val pathPoints = mutableListOf<LatLng>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        
        NotificationHelper.createNotificationChannel(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)
        
        setupClickListeners()
        checkLocationPermissions()
    }

    private fun setupClickListeners() {
        binding.btnStartStop.setOnClickListener {
            if (isTripActive) stopTrip() else startTrip()
        }
        
        binding.btnViewProfile.setOnClickListener {
            startActivity(Intent(this, DriverProfileActivity::class.java))
        }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap.uiSettings.isZoomControlsEnabled = true
        googleMap.uiSettings.isMyLocationButtonEnabled = true
        
        if (hasLocationPermissions()) {
            enableMyLocation()
        }
    }

    private fun checkLocationPermissions() {
        if (!hasLocationPermissions()) {
            EasyPermissions.requestPermissions(
                this,
                getString(R.string.permission_location_rationale),
                LOCATION_PERMISSION_REQUEST_CODE,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    private fun hasLocationPermissions(): Boolean {
        return EasyPermissions.hasPermissions(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    private fun enableMyLocation() {
        if (hasLocationPermissions()) {
            try {
                googleMap.isMyLocationEnabled = true
                getCurrentLocation()
            } catch (e: SecurityException) {
                e.printStackTrace()
            }
        }
    }

    private fun getCurrentLocation() {
        if (!hasLocationPermissions()) return
        
        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                location?.let {
                    val currentLatLng = LatLng(it.latitude, it.longitude)
                    googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 15f))
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private fun startTrip() {
        if (!hasLocationPermissions()) {
            checkLocationPermissions()
            return
        }
        
        isTripActive = true
        startTime = System.currentTimeMillis()
        totalDistance = 0f
        lastLocation = null
        pathPoints.clear()
        
        binding.btnStartStop.apply {
            text = getString(R.string.stop_trip)
            setIconResource(R.drawable.ic_stop)
            setBackgroundColor(getColor(R.color.red))
        }
        
        startLocationUpdates()
        startTimerUpdates()
        
        Toast.makeText(this, "Course démarrée", Toast.LENGTH_SHORT).show()
    }

    private fun stopTrip() {
        isTripActive = false
        stopLocationUpdates()
        stopTimerUpdates()
        
        val timeInMinutes = LocationHelper.calculateTimeInMinutes(startTime)
        val tripData = TripData(
            distance = totalDistance,
            timeInMinutes = timeInMinutes,
            startTime = startTime,
            endTime = System.currentTimeMillis()
        ).calculateFare()
        
        NotificationHelper.showTripCompletedNotification(
            this,
            tripData.distance,
            tripData.timeInMinutes,
            tripData.totalFare
        )
        
        val intent = Intent(this, TripSummaryActivity::class.java).apply {
            putExtra("TRIP_DATA", tripData)
        }
        startActivity(intent)
        
        resetUI()
    }

    private fun startLocationUpdates() {
        if (!hasLocationPermissions()) return
        
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            5000
        ).apply {
            setMinUpdateIntervalMillis(3000)
        }.build()
        
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    updateLocation(location)
                }
            }
        }
        
        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private fun stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    private fun updateLocation(location: Location) {
        val currentLatLng = LatLng(location.latitude, location.longitude)
        
        lastLocation?.let {
            val distance = LocationHelper.calculateDistance(
                it.latitude,
                it.longitude,
                location.latitude,
                location.longitude
            )
            totalDistance += distance
        }
        
        lastLocation = location
        pathPoints.add(currentLatLng)
        
        googleMap.animateCamera(CameraUpdateFactory.newLatLng(currentLatLng))
        
        if (pathPoints.size > 1) {
            googleMap.addPolyline(
                PolylineOptions()
                    .addAll(pathPoints)
                    .color(getColor(R.color.red))
                    .width(10f)
            )
        }
        
        updateTripUI()
    }

    private fun startTimerUpdates() {
        updateHandler.post(object : Runnable {
            override fun run() {
                if (isTripActive) {
                    updateTripUI()
                    updateHandler.postDelayed(this, 1000)
                }
            }
        })
    }

    private fun stopTimerUpdates() {
        updateHandler.removeCallbacksAndMessages(null)
    }

    private fun updateTripUI() {
        val timeInMinutes = LocationHelper.calculateTimeInMinutes(startTime)
        val tripData = TripData(
            distance = totalDistance,
            timeInMinutes = timeInMinutes
        ).calculateFare()
        
        binding.tvDistance.text = LocationHelper.formatDistance(tripData.distance)
        binding.tvTime.text = timeInMinutes.toString()
        binding.tvFare.text = LocationHelper.formatFare(tripData.totalFare)
    }

    private fun resetUI() {
        binding.tvDistance.text = "0.00"
        binding.tvTime.text = "0"
        binding.tvFare.text = "0.00"
        
        binding.btnStartStop.apply {
            text = getString(R.string.start_trip)
            setIconResource(R.drawable.ic_play)
            setBackgroundColor(getColor(R.color.taxi_yellow))
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        EasyPermissions.onRequestPermissionsResult(requestCode, permissions, grantResults, this)
    }

    override fun onPermissionsGranted(requestCode: Int, perms: MutableList<String>) {
        enableMyLocation()
    }

    override fun onPermissionsDenied(requestCode: Int, perms: MutableList<String>) {
        Toast.makeText(
            this,
            getString(R.string.permission_denied_message),
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isTripActive) {
            stopLocationUpdates()
            stopTimerUpdates()
        }
    }

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1001
    }
}
