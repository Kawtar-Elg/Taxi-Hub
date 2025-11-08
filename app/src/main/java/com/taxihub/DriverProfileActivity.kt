package com.taxihub

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.taxihub.databinding.ActivityDriverProfileBinding
import com.taxihub.models.DriverInfo
import com.taxihub.utils.QRCodeGenerator

class DriverProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDriverProfileBinding

    private val driverInfo = DriverInfo(
        name = "EL GADDI Kawtar",
        age = "19 ans",
        license = "Permis B",
        experience = "12 ans d'expérience",
        phone = "+212 6 12 34 56 78",
        rating = "4.8/5.0"
    )

    companion object {
        private const val CALL_PERMISSION_REQUEST_CODE = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDriverProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.driver_profile)
        }

        setupDriverProfile()
        generateQRCode()
        setupCallButton()
    }

    private fun setupDriverProfile() {
        binding.apply {
            tvProfileName.text = driverInfo.name
            tvProfileAge.text = driverInfo.age
            tvProfileLicense.text = driverInfo.license
            tvProfileExperience.text = driverInfo.experience
            tvProfilePhone.text = driverInfo.phone
            tvProfileRating.text = driverInfo.rating
        }
    }

    private fun setupCallButton() {
        binding.ivCallButton.setOnClickListener {
            checkCallPermissionAndMakeCall()
        }
    }

    private fun checkCallPermissionAndMakeCall() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED -> {
                // Permission déjà accordée
                makePhoneCall(driverInfo.phone)
            }
            ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.CALL_PHONE
            ) -> {
                // Expliquer pourquoi on a besoin de la permission
                Toast.makeText(
                    this,
                    "Permission nécessaire pour passer des appels",
                    Toast.LENGTH_LONG
                ).show()
                requestCallPermission()
            }
            else -> {
                // Demander la permission
                requestCallPermission()
            }
        }
    }

    private fun requestCallPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.CALL_PHONE),
            CALL_PERMISSION_REQUEST_CODE
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            CALL_PERMISSION_REQUEST_CODE -> {
                if (grantResults.isNotEmpty() &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    // Permission accordée
                    makePhoneCall(driverInfo.phone)
                } else {
                    // Permission refusée
                    Toast.makeText(
                        this,
                        "Permission refusée. Impossible de passer l'appel",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun makePhoneCall(phoneNumber: String) {
        val cleanNumber = phoneNumber.replace(" ", "")

        val intent = Intent(Intent.ACTION_CALL).apply {
            data = Uri.parse("tel:$cleanNumber")
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Impossible de passer l'appel",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun generateQRCode() {
        val qrContent = driverInfo.toQRString()
        val qrBitmap = QRCodeGenerator.generateQRCode(qrContent, 512, 512)

        qrBitmap?.let {
            binding.ivQRCode.setImageBitmap(it)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}