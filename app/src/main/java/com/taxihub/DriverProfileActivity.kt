package com.taxihub

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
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
