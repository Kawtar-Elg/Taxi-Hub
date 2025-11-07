package com.taxihub

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.taxihub.databinding.ActivityTripSummaryBinding
import com.taxihub.models.TripData
import com.taxihub.utils.LocationHelper

class TripSummaryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTripSummaryBinding
    private var tripData: TripData? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTripSummaryBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.trip_summary)
        }
        
        tripData = intent.getParcelableExtra("TRIP_DATA")
        
        setupTripSummary()
        setupClickListeners()
    }

    private fun setupTripSummary() {
        tripData?.let { data ->
            binding.apply {
                tvSummaryDistance.text = "${LocationHelper.formatDistance(data.distance)} ${getString(R.string.km_unit)}"
                tvSummaryTime.text = "${data.timeInMinutes} ${getString(R.string.minutes_unit)}"
                tvSummaryTotalFare.text = "${LocationHelper.formatFare(data.totalFare)} ${getString(R.string.currency_unit)}"
                
                tvSummaryBaseFare.text = "${LocationHelper.formatFare(data.baseFare)} ${getString(R.string.currency_unit)}"
                tvSummaryDistanceFare.text = "${LocationHelper.formatFare(data.distanceFare)} ${getString(R.string.currency_unit)}"
                tvSummaryTimeFare.text = "${LocationHelper.formatFare(data.timeFare)} ${getString(R.string.currency_unit)}"
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnNewTrip.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }
        
        binding.btnShareReceipt.setOnClickListener {
            shareReceipt()
        }
    }

    private fun shareReceipt() {
        tripData?.let { data ->
            val receiptText = """
                🚖 TaxiHub - Reçu de Course
                
                📍 Distance: ${LocationHelper.formatDistance(data.distance)} km
                ⏱️ Temps: ${data.timeInMinutes} min
                
                💰 Détails du tarif:
                   Tarif de base: ${LocationHelper.formatFare(data.baseFare)} DH
                   Tarif distance: ${LocationHelper.formatFare(data.distanceFare)} DH
                   Tarif temps: ${LocationHelper.formatFare(data.timeFare)} DH
                   
                💵 Total: ${LocationHelper.formatFare(data.totalFare)} DH
                
                Merci d'avoir utilisé TaxiHub! 🚕
            """.trimIndent()
            
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Reçu TaxiHub")
                putExtra(Intent.EXTRA_TEXT, receiptText)
            }
            
            startActivity(Intent.createChooser(shareIntent, getString(R.string.share_receipt)))
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
