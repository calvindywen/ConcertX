package com.example.concertx.ui.gate

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.booking.TicketCodes
import com.example.concertx.data.booking.TicketStatus
import com.example.concertx.databinding.ActivityGateScannerBinding
import com.example.concertx.util.Formatters
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.trimmedText
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class GateScannerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGateScannerBinding
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var analysisExecutor: ExecutorService
    private var cameraProvider: ProcessCameraProvider? = null

    @Volatile
    private var isShowingResult = false

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else showCameraUnavailable()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        binding = ActivityGateScannerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)
        analysisExecutor = Executors.newSingleThreadExecutor()
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.buttonCheck.setOnClickListener { checkManualCode() }
        binding.editCode.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                checkManualCode()
                true
            } else {
                false
            }
        }
        binding.buttonNext.setOnClickListener { hideResult() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        analysisExecutor.shutdown()
        super.onDestroy()
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = try {
                future.get()
            } catch (_: Exception) {
                showCameraUnavailable()
                return@addListener
            }
            cameraProvider = provider
            val preview = Preview.Builder().build().also { it.surfaceProvider = binding.preview.surfaceProvider }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { useCase ->
                    useCase.setAnalyzer(analysisExecutor, QrAnalyzer { text ->
                        if (!isShowingResult) runOnUiThread { validate(text) }
                    })
                }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                binding.textCameraStatus.setText(R.string.gate_point_camera)
            } catch (_: IllegalArgumentException) {
                showCameraUnavailable()
            } catch (_: IllegalStateException) {
                showCameraUnavailable()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun showCameraUnavailable() {
        binding.scanFrame.isVisible = false
        binding.textCameraStatus.setText(R.string.gate_camera_unavailable)
    }

    private fun checkManualCode() {
        val input = binding.editCode.trimmedText()
        if (input.isEmpty()) {
            binding.editCode.error = getString(R.string.gate_manual_required)
            return
        }
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(binding.editCode.windowToken, 0)
        validate(input)
    }

    private fun validate(raw: String) {
        if (isShowingResult) return
        isShowingResult = true
        val code = TicketCodes.parse(raw)
        val item = code?.let { databaseHelper.findByTicketCode(it) }
        val now = System.currentTimeMillis()
        val result = when {
            item == null -> GateResult(R.drawable.ic_error, R.color.status_error, getString(R.string.gate_invalid_title), getString(R.string.gate_invalid_detail))
            item.status.canEnter && databaseHelper.checkIn(item.transactionId, now) -> {
                val seats = if (item.seats.isEmpty()) {
                    resources.getQuantityString(R.plurals.booking_summary_standing, item.quantity, item.quantity, getString(item.section.labelRes))
                } else {
                    resources.getQuantityString(
                        R.plurals.booking_summary_seats, item.quantity, item.quantity,
                        getString(item.section.labelRes), item.seats.joinToString(", ")
                    )
                }
                val detail = getString(
                    R.string.gate_valid_detail,
                    databaseHelper.getUser(item.userId)?.username.orEmpty(),
                    item.title,
                    seats
                )
                val extra = if (item.status == TicketStatus.PAY_AT_VENUE) {
                    "\n" + getString(R.string.gate_collect_payment, Formatters.rupiah(this, item.totalPrice))
                } else {
                    ""
                }
                GateResult(R.drawable.ic_check_circle, R.color.status_success, getString(R.string.gate_valid_title), detail + extra)
            }
            item.status == TicketStatus.CHECKED_IN -> GateResult(
                R.drawable.ic_error, R.color.status_warning,
                getString(R.string.gate_used_title),
                getString(R.string.gate_used_detail, Formatters.dateTime(item.checkedInAt))
            )
            item.status == TicketStatus.WAITING_PAYMENT -> GateResult(
                R.drawable.ic_error, R.color.status_warning,
                getString(R.string.gate_unpaid_title), getString(R.string.gate_unpaid_detail)
            )
            else -> GateResult(
                R.drawable.ic_error, R.color.status_error,
                getString(R.string.gate_void_title),
                getString(R.string.gate_void_detail, getString(item.status.labelRes))
            )
        }
        showResult(result)
    }

    private fun showResult(result: GateResult) {
        val color = ContextCompat.getColor(this, result.colorRes)
        binding.scanFrame.setAccent(color)
        binding.scanFrame.setScanning(false)
        binding.imageResult.setImageResource(result.iconRes)
        binding.imageResult.setColorFilter(color)
        binding.textResultTitle.text = result.title
        binding.textResultTitle.setTextColor(color)
        binding.textResultDetail.text = result.detail
        binding.root.performHapticFeedback(
            if (result.colorRes == R.color.status_success) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
        )
        val card = binding.cardResult
        card.isVisible = true
        card.translationY = card.height.toFloat().coerceAtLeast(RESULT_SLIDE_DP * resources.displayMetrics.density)
        card.animate().translationY(0f).setDuration(RESULT_ANIMATION_MILLIS)
            .setInterpolator(FastOutSlowInInterpolator()).start()
        binding.imageResult.scaleX = 0f
        binding.imageResult.scaleY = 0f
        binding.imageResult.animate().scaleX(1f).scaleY(1f).setStartDelay(ICON_DELAY_MILLIS)
            .setDuration(ICON_ANIMATION_MILLIS).setInterpolator(android.view.animation.OvershootInterpolator()).start()
    }

    private fun hideResult() {
        val card = binding.cardResult
        card.animate().translationY(card.height.toFloat()).setDuration(RESULT_ANIMATION_MILLIS)
            .withEndAction {
                card.visibility = android.view.View.INVISIBLE
                binding.editCode.text?.clear()
                binding.scanFrame.setAccent(ContextCompat.getColor(this, R.color.section_cat2))
                binding.scanFrame.setScanning(true)
                binding.root.postDelayed({ isShowingResult = false }, RESCAN_DELAY_MILLIS)
            }
            .start()
    }

    private data class GateResult(val iconRes: Int, val colorRes: Int, val title: String, val detail: String)

    private companion object {
        const val RESULT_SLIDE_DP = 320f
        const val RESULT_ANIMATION_MILLIS = 350L
        const val ICON_DELAY_MILLIS = 150L
        const val ICON_ANIMATION_MILLIS = 400L
        const val RESCAN_DELAY_MILLIS = 600L
    }
}
