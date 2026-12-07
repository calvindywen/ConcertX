package com.example.concertx.ui.booking

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.concertx.R
import com.example.concertx.data.booking.Seat
import com.example.concertx.data.booking.SeatSection
import com.example.concertx.databinding.ActivitySeatViewBinding
import com.example.concertx.ui.booking.venue3d.VenueRenderer
import com.example.concertx.util.applySystemBarsPadding

class SeatViewActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySeatViewBinding
    private lateinit var renderer: VenueRenderer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        binding = ActivitySeatViewBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        val section = SeatSection.fromName(intent.getStringExtra(EXTRA_SECTION))
        val seat = intent.getStringExtra(EXTRA_SEAT)?.let { Seat.parse(section, it) }
        val sectionColors = SeatSection.entries.associateWith { ContextCompat.getColor(this, it.colorRes) }
        renderer = VenueRenderer(seat, sectionColors, ContextCompat.getColor(this, R.color.venue_night))
        binding.glVenue.attach(renderer)

        val sectionName = getString(section.labelRes)
        binding.textSeatTitle.text = if (seat == null) {
            getString(R.string.seat_view_title_standing, sectionName)
        } else {
            getString(R.string.seat_view_title_seat, sectionName, Seat.rowLetter(seat.row), seat.number)
        }
        binding.buttonClose.setOnClickListener { finish() }
        binding.toggleCamera.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val mode = if (checkedId == R.id.button_overview) {
                VenueRenderer.CameraMode.OVERVIEW
            } else {
                VenueRenderer.CameraMode.SEAT
            }
            binding.glVenue.queueEvent { renderer.setCameraMode(mode) }
        }

        binding.cardInfo.translationY = INFO_SLIDE_DISTANCE * resources.displayMetrics.density
        binding.cardInfo.alpha = 0f
        binding.cardInfo.animate()
            .translationY(0f)
            .alpha(1f)
            .setStartDelay(INFO_DELAY_MILLIS)
            .setDuration(INFO_DURATION_MILLIS)
            .start()
    }

    override fun onResume() {
        super.onResume()
        binding.glVenue.onResume()
    }

    override fun onPause() {
        binding.glVenue.onPause()
        super.onPause()
    }

    companion object {
        private const val EXTRA_SECTION = "extra_section"
        private const val EXTRA_SEAT = "extra_seat"
        private const val INFO_SLIDE_DISTANCE = 120f
        private const val INFO_DELAY_MILLIS = 1600L
        private const val INFO_DURATION_MILLIS = 500L

        fun newIntent(context: Context, section: SeatSection, seat: String?): Intent =
            Intent(context, SeatViewActivity::class.java)
                .putExtra(EXTRA_SECTION, section.name)
                .putExtra(EXTRA_SEAT, seat)
    }
}
