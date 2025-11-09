package com.taxihub

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.imageview.ShapeableImageView

class UpdateDriverNameActivity : AppCompatActivity() {

    private lateinit var ivDriverPhoto: ShapeableImageView
    private lateinit var btnChangePhoto: MaterialButton
    private lateinit var etFirstName: EditText
    private lateinit var etLastName: EditText
    private lateinit var etPhone: EditText
    private lateinit var etEmail: EditText
    private lateinit var btnSaveChanges: MaterialButton
    private lateinit var btnCancel: MaterialButton

    private var selectedImageUri: Uri? = null

    // ---- Modern image picker (gallery or camera)
    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { uri ->
                    selectedImageUri = uri
                    ivDriverPhoto.setImageURI(uri)
                    Toast.makeText(this, "Photo mise à jour", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_update_driver_name)

        initializeViews()
        loadDriverData()
        setupListeners()
    }

    private fun initializeViews() {
        ivDriverPhoto = findViewById(R.id.ivDriverPhoto)
        btnChangePhoto = findViewById(R.id.btnChangePhoto)
        etFirstName = findViewById(R.id.etFirstName)
        etLastName = findViewById(R.id.etLastName)
        etPhone = findViewById(R.id.etPhone)
        etEmail = findViewById(R.id.etEmail)
        btnSaveChanges = findViewById(R.id.btnSaveChanges)
        btnCancel = findViewById(R.id.btnCancel)
    }

    private fun loadDriverData() {
        val sharedPref = getSharedPreferences("DriverProfile", Context.MODE_PRIVATE)

        etFirstName.setText(sharedPref.getString("first_name", ""))
        etLastName.setText(sharedPref.getString("last_name", ""))
        etPhone.setText(sharedPref.getString("phone", ""))
        etEmail.setText(sharedPref.getString("email", ""))

        // Load saved photo if available
        val photoUriString = sharedPref.getString("photo_uri", null)
        photoUriString?.let {
            ivDriverPhoto.setImageURI(Uri.parse(it))
        }
    }

    private fun setupListeners() {
        btnChangePhoto.setOnClickListener {
            checkGalleryPermissionAndPickImage()
        }

        btnSaveChanges.setOnClickListener {
            saveDriverData()
        }

        btnCancel.setOnClickListener {
            finish()
        }
    }

    // ---- Permission check for image picking ----
    private fun checkGalleryPermissionAndPickImage() {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                Manifest.permission.READ_MEDIA_IMAGES
            else
                Manifest.permission.READ_EXTERNAL_STORAGE

        if (ContextCompat.checkSelfPermission(this, permission)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(permission), 100)
        } else {
            openGalleryPicker()
        }
    }

    // ---- Open gallery ----
    private fun openGalleryPicker() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }

    // ---- Save all fields ----
    private fun saveDriverData() {
        val firstName = etFirstName.text.toString().trim()
        val lastName = etLastName.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        val email = etEmail.text.toString().trim()

        if (firstName.isEmpty()) {
            etFirstName.error = "Le prénom est requis"
            etFirstName.requestFocus()
            return
        }

        if (lastName.isEmpty()) {
            etLastName.error = "Le nom est requis"
            etLastName.requestFocus()
            return
        }

        if (phone.isEmpty()) {
            etPhone.error = "Le téléphone est requis"
            etPhone.requestFocus()
            return
        }

        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "Email invalide"
            etEmail.requestFocus()
            return
        }

        val sharedPref = getSharedPreferences("DriverProfile", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putString("first_name", firstName)
            putString("last_name", lastName)
            putString("full_name", "$firstName $lastName")
            putString("phone", phone)
            putString("email", email)
            selectedImageUri?.let { putString("photo_uri", it.toString()) }
            apply()
        }

        Toast.makeText(this, "Profil mis à jour avec succès!", Toast.LENGTH_SHORT).show()
        setResult(Activity.RESULT_OK)
        finish()
    }

    // ---- Handle permission result ----
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            openGalleryPicker()
        } else {
            Toast.makeText(this, "Permission refusée", Toast.LENGTH_SHORT).show()
        }
    }
}
