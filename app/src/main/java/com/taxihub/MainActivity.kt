package com.taxihub

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.MenuItem
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.gms.location.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.navigation.NavigationView
import com.taxihub.databinding.ActivityMainBinding
import com.taxihub.models.TripData
import com.taxihub.utils.LocationHelper
import com.taxihub.utils.NotificationHelper
import pub.devrel.easypermissions.EasyPermissions
import java.io.IOException
import kotlin.math.*

class MainActivity : AppCompatActivity(),
    OnMapReadyCallback,
    EasyPermissions.PermissionCallbacks,
    NavigationView.OnNavigationItemSelectedListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var googleMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var drawerLayout: DrawerLayout

    // Driver Profile Elements
    private lateinit var tvDriverName: TextView
    private lateinit var btnViewProfile: ImageButton
    private lateinit var ivDriverProfile: ShapeableImageView

    // Route planning data
    private var startLatLng: LatLng? = null
    private var endLatLng: LatLng? = null
    private var plannedPolyline: Polyline? = null

    // Real-time trip
    private var isTripActive = false
    private var startTime: Long = 0
    private var totalDistance: Float = 0f
    private var lastLocation: Location? = null
    private val pathPoints = mutableListOf<LatLng>()
    private val updateHandler = Handler(Looper.getMainLooper())

    // Tariff configuration (in DH)
    private val BASE_FARE = 2.50
    private val RATE_PER_KM = 7.00
    private val RATE_PER_MINUTE = 1.50

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1001
        private const val UPDATE_PROFILE_REQUEST = 200
        private const val IMAGE_PICK_PERMISSION_REQUEST = 101
    }

    // ---------------- IMAGE PICKER ----------------
    private var selectedImageUri: Uri? = null
    private val pickImageLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { uri ->
                    selectedImageUri = uri
                    ivDriverProfile.setImageURI(uri)
                    Toast.makeText(this, "Photo mise à jour", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        NotificationHelper.createNotificationChannel(this)

        // Drawer setup
        drawerLayout = binding.drawerLayout
        binding.navigationView.setNavigationItemSelectedListener(this)

        // Driver profile
        tvDriverName = binding.tvDriverName
        btnViewProfile = binding.btnViewProfile
        ivDriverProfile = binding.ivDriverProfile

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        loadDriverProfile()
        setupClickListeners()
        checkLocationPermissions()
    }

    // ---------------- DRIVER PROFILE ----------------
    private fun loadDriverProfile() {
        val sharedPref = getSharedPreferences("DriverProfile", Context.MODE_PRIVATE)
        val fullName = sharedPref.getString("full_name", "John Doe")
        tvDriverName.text = fullName

        // Load saved profile photo
        val photoUriStr = sharedPref.getString("photo_uri", null)
        photoUriStr?.let { ivDriverProfile.setImageURI(Uri.parse(it)) }
    }

    private fun setupClickListeners() {
        // Open drawer via button
        binding.btnOpenDrawer.setOnClickListener { drawerLayout.openDrawer(GravityCompat.START) }

        // Edit profile
        btnViewProfile.setOnClickListener {
            val intent = Intent(this, UpdateDriverNameActivity::class.java)
            startActivityForResult(intent, UPDATE_PROFILE_REQUEST)
        }

        // Change profile photo
        ivDriverProfile.setOnClickListener { checkGalleryPermissionAndPickImage() }

        // Trip buttons
        binding.btnCurrentLocation.setOnClickListener { getCurrentLocationAsStart() }
        binding.btnCalculateRoute.setOnClickListener { planRoute() }
        binding.btnStartTrip.setOnClickListener { startTrip() }
        binding.btnStopTrip.setOnClickListener { stopTrip() }
    }

    // ---------------- LOCATION PERMISSIONS ----------------
    private fun checkLocationPermissions() {
        if (!hasLocationPermissions()) {
            EasyPermissions.requestPermissions(
                this,
                "Cette application nécessite l'accès à votre localisation pour fonctionner.",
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
            try { googleMap.isMyLocationEnabled = true }
            catch (e: SecurityException) {
                Toast.makeText(this, "Permission de localisation requise", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------------- IMAGE PICKING ----------------
    private fun checkGalleryPermissionAndPickImage() {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                Manifest.permission.READ_MEDIA_IMAGES
            else
                Manifest.permission.READ_EXTERNAL_STORAGE

        if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(permission), IMAGE_PICK_PERMISSION_REQUEST)
        } else openGalleryPicker()
    }

    private fun openGalleryPicker() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }

    // ---------------- MAP ----------------
    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap.uiSettings.isZoomControlsEnabled = true
        googleMap.uiSettings.isMyLocationButtonEnabled = false
        if (hasLocationPermissions()) enableMyLocation()
    }

    private fun getCurrentLocationAsStart() {
        if (!hasLocationPermissions()) { checkLocationPermissions(); return }

        binding.btnCurrentLocation.isEnabled = false
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let {
                try {
                    val geocoder = Geocoder(this)
                    val addresses: List<Address>? = geocoder.getFromLocation(it.latitude, it.longitude, 1)
                    if (!addresses.isNullOrEmpty()) {
                        val address = addresses[0]
                        binding.etStartPoint.setText(address.getAddressLine(0))
                        startLatLng = LatLng(it.latitude, it.longitude)
                        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(startLatLng!!, 15f))
                        Toast.makeText(this, "Position actuelle localisée", Toast.LENGTH_SHORT).show()
                    } else Toast.makeText(this, "Impossible de trouver l'adresse", Toast.LENGTH_SHORT).show()
                } catch (e: IOException) {
                    Toast.makeText(this, "Erreur de géocodage inverse", Toast.LENGTH_SHORT).show()
                }
            } ?: Toast.makeText(this, "Impossible d'obtenir la position actuelle", Toast.LENGTH_SHORT).show()
            binding.btnCurrentLocation.isEnabled = true
        }.addOnFailureListener { e ->
            Toast.makeText(this, "Erreur: ${e.message}", Toast.LENGTH_SHORT).show()
            binding.btnCurrentLocation.isEnabled = true
        }
    }

    // ---------------- ROUTE ----------------
    private fun planRoute() {
        val startText = binding.etStartPoint.text.toString().trim()
        val endText = binding.etEndPoint.text.toString().trim()
        if (startText.isEmpty() || endText.isEmpty()) { Toast.makeText(this, "Veuillez remplir les deux adresses", Toast.LENGTH_SHORT).show(); return }

        val geocoder = Geocoder(this)
        try {
            if (startLatLng == null) {
                val startList = geocoder.getFromLocationName(startText, 1)
                if (!startList.isNullOrEmpty()) startLatLng = LatLng(startList[0].latitude, startList[0].longitude)
            }
            val endList = geocoder.getFromLocationName(endText, 1)
            if (!endList.isNullOrEmpty()) endLatLng = LatLng(endList[0].latitude, endList[0].longitude)

            if (startLatLng != null && endLatLng != null) {
                drawPlannedRoute()
                calculateAndDisplayEstimatedFare()
                binding.layoutEstimatedPrice.visibility = View.VISIBLE
                binding.btnStartTrip.visibility = View.VISIBLE
            } else Toast.makeText(this, "Impossible de trouver une ou les deux adresses", Toast.LENGTH_SHORT).show()
        } catch (e: IOException) {
            Toast.makeText(this, "Erreur lors du géocodage", Toast.LENGTH_SHORT).show()
        }
    }

    private fun drawPlannedRoute() {
        plannedPolyline?.remove()
        googleMap.clear()
        googleMap.addMarker(MarkerOptions().position(startLatLng!!).title("Départ").icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)))
        googleMap.addMarker(MarkerOptions().position(endLatLng!!).title("Arrivée").icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)))

        plannedPolyline = googleMap.addPolyline(PolylineOptions().add(startLatLng!!, endLatLng!!).width(10f).color(getColor(R.color.taxi_yellow)).geodesic(true))
        val bounds = LatLngBounds.Builder().include(startLatLng!!).include(endLatLng!!).build()
        googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 150))
    }

    private fun calculateHaversineDistance(start: LatLng, end: LatLng): Double {
        val R = 6371.0
        val lat1 = Math.toRadians(start.latitude)
        val lat2 = Math.toRadians(end.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(end.longitude - start.longitude)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return R * c
    }

    private fun calculateAndDisplayEstimatedFare() {
        val distanceKm = calculateHaversineDistance(startLatLng!!, endLatLng!!)
        val durationMin = (distanceKm / 40.0) * 60.0
        val estimatedTrip = TripData(distance = distanceKm.toFloat(), timeInMinutes = durationMin.toLong())
            .calculateFare(BASE_FARE, RATE_PER_KM, RATE_PER_MINUTE)

        binding.tvEstimatedDistance.text = String.format("%.2f km", distanceKm)
        binding.tvEstimatedDuration.text = String.format("%.0f min", durationMin)
        binding.tvEstimatedPrice.text = String.format("%.2f DH", estimatedTrip.totalFare)
    }

    // ---------------- TRIP ----------------
    private fun startTrip() {
        if (!hasLocationPermissions()) { checkLocationPermissions(); return }
        isTripActive = true; startTime = System.currentTimeMillis(); totalDistance = 0f; lastLocation = null; pathPoints.clear()
        binding.cardRoutePlanning.visibility = View.GONE; binding.layoutTaximeter.visibility = View.VISIBLE
        startLocationUpdates(); startTimerUpdates()
        Toast.makeText(this, "Trajet démarré !", Toast.LENGTH_SHORT).show()
    }

    private fun stopTrip() {
        isTripActive = false
        stopLocationUpdates(); stopTimerUpdates()
        val timeInMinutes = LocationHelper.calculateTimeInMinutes(startTime)
        val finalTripData = TripData(distance = totalDistance, timeInMinutes = timeInMinutes, startTime = startTime, endTime = System.currentTimeMillis())
            .calculateFare(BASE_FARE, RATE_PER_KM, RATE_PER_MINUTE)

        NotificationHelper.showTripCompletedNotification(this, finalTripData.distance, finalTripData.timeInMinutes, finalTripData.totalFare)
        startActivity(Intent(this, TripSummaryActivity::class.java).apply { putExtra("TRIP_DATA", finalTripData) })
        resetToPlanningMode()
    }

    private fun startLocationUpdates() {
        if (!hasLocationPermissions()) return
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000).setMinUpdateIntervalMillis(2000).build()
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { updateTripLocation(it) }
            }
        }
        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
    }

    private fun stopLocationUpdates() { fusedLocationClient.removeLocationUpdates(locationCallback) }

    private fun updateTripLocation(location: Location) {
        val currentLatLng = LatLng(location.latitude, location.longitude)
        lastLocation?.let {
            totalDistance += LocationHelper.calculateDistance(it.latitude, it.longitude, location.latitude, location.longitude)
        }
        lastLocation = location
        pathPoints.add(currentLatLng)
        googleMap.animateCamera(CameraUpdateFactory.newLatLng(currentLatLng))
        googleMap.clear()
        if (pathPoints.size > 1) googleMap.addPolyline(PolylineOptions().addAll(pathPoints).color(getColor(R.color.red)).width(10f))
        updateLiveUI()
    }



    private fun startTimerUpdates() {
        updateHandler.post(object : Runnable {
            override fun run() {
                if (isTripActive) { updateLiveUI(); updateHandler.postDelayed(this, 1000) }
            }
        })
    }

    private fun stopTimerUpdates() { updateHandler.removeCallbacksAndMessages(null) }

    private fun updateLiveUI() {
        val timeInMinutes = LocationHelper.calculateTimeInMinutes(startTime)
        val liveTrip = TripData(distance = totalDistance, timeInMinutes = timeInMinutes).calculateFare(BASE_FARE, RATE_PER_KM, RATE_PER_MINUTE)
        binding.tvDistance.text = LocationHelper.formatDistance(liveTrip.distance)
        binding.tvTime.text = liveTrip.timeInMinutes.toString()
        binding.tvFare.text = LocationHelper.formatFare(liveTrip.totalFare)
    }

    private fun resetToPlanningMode() {
        binding.cardRoutePlanning.visibility = View.VISIBLE
        binding.layoutTaximeter.visibility = View.GONE
        binding.layoutEstimatedPrice.visibility = View.GONE
        binding.btnStartTrip.visibility = View.GONE
        binding.etStartPoint.setText(""); binding.etEndPoint.setText("")
        startLatLng = null; endLatLng = null; pathPoints.clear()
        googleMap.clear()
        binding.tvDistance.text = "0.00"; binding.tvTime.text = "0"; binding.tvFare.text = "0.00"
    }

    // ---------------- PERMISSIONS ----------------
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        EasyPermissions.onRequestPermissionsResult(requestCode, permissions, grantResults, this)
        if (requestCode == IMAGE_PICK_PERMISSION_REQUEST && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            openGalleryPicker()
        }
    }

    override fun onPermissionsGranted(requestCode: Int, perms: MutableList<String>) { if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) enableMyLocation() }
    override fun onPermissionsDenied(requestCode: Int, perms: MutableList<String>) {
        Toast.makeText(this, "Permission refusée. L'application ne peut pas fonctionner sans accès à la localisation.", Toast.LENGTH_LONG).show()
    }

    override fun onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) drawerLayout.closeDrawer(GravityCompat.START) else super.onBackPressed()
    }

    override fun onDestroy() { super.onDestroy(); if (isTripActive) stopTrip() }

    // ---------------- NAVIGATION ----------------
    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_home -> Toast.makeText(this, "Infos", Toast.LENGTH_SHORT).show()
            R.id.nav_settings -> Toast.makeText(this, "Settings", Toast.LENGTH_SHORT).show()
            R.id.nav_support -> Toast.makeText(this, "Support", Toast.LENGTH_SHORT).show()
            R.id.nav_logout -> Toast.makeText(this, "Déconnexion...", Toast.LENGTH_SHORT).show()
            R.id.nav_profile -> {
                val intent = Intent(this, DriverProfileActivity::class.java)
                startActivity(intent)
            }

        }
        drawerLayout.closeDrawer(GravityCompat.START)
        return true
    }
}
