package com.signaldetector.ui

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.signaldetector.R
import com.signaldetector.databinding.ActivityMainBinding
import com.signaldetector.model.SignalData
import com.signaldetector.model.SignalQuality
import com.signaldetector.utils.PermissionHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Main (and only) screen of the Signal Detector app.
 *
 * Responsibilities:
 *  - Request required permissions on first launch
 *  - Observe [SignalViewModel.uiState] and render the appropriate UI
 *  - Format raw [SignalData] values for human-readable display
 *  - Start/stop polling in sync with the Activity lifecycle
 *
 * Uses ViewBinding to eliminate all findViewById calls.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: SignalViewModel by viewModels()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    // ── Permission launcher ───────────────────────────────────────────────────

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val allGranted = results.values.all { it }
            if (allGranted) {
                viewModel.startPolling()
            } else {
                viewModel.onPermissionDenied()
            }
        }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupClickListeners()
        observeViewModel()
        checkAndRequestPermissions()
    }

    override fun onStart() {
        super.onStart()
        // Resume polling when coming back to foreground (if permissions are already granted)
        if (PermissionHelper.hasAllPermissions(this)) {
            viewModel.startPolling()
        }
    }

    override fun onStop() {
        super.onStop()
        // Pause polling when app goes to background to save battery
        viewModel.stopPolling()
    }

    // ── Permission handling ───────────────────────────────────────────────────

    private fun checkAndRequestPermissions() {
        if (PermissionHelper.hasAllPermissions(this)) {
            viewModel.startPolling()
        } else {
            permissionLauncher.launch(PermissionHelper.REQUIRED_PERMISSIONS)
        }
    }

    // ── UI setup ──────────────────────────────────────────────────────────────

    private fun setupClickListeners() {
        // "Grant Permissions" button — shown when permissions are denied
        binding.btnGrantPermissions.setOnClickListener {
            // If user has permanently denied, redirect to system settings
            val missing = PermissionHelper.getMissingPermissions(this)
            if (missing.isEmpty()) {
                viewModel.startPolling()
            } else {
                permissionLauncher.launch(missing)
            }
        }

        // "Open Settings" button — deep-link to app permission settings
        binding.btnOpenSettings.setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        }

        // "Retry" button — shown on error states (airplane mode, no SIM, etc.)
        binding.btnRetry.setOnClickListener {
            checkAndRequestPermissions()
        }
    }

    // ── ViewModel observation ─────────────────────────────────────────────────

    private fun observeViewModel() {
        viewModel.uiState.observe(this) { state ->
            when (state) {
                is SignalUiState.Loading     -> showLoading()
                is SignalUiState.NoPermission -> showPermissionDenied()
                is SignalUiState.Success     -> showSignalData(state.data)
                is SignalUiState.Error       -> showError(state.message)
            }
        }
    }

    // ── State renderers ───────────────────────────────────────────────────────

    private fun showLoading() {
        binding.progressBar.visibility     = View.VISIBLE
        binding.layoutContent.visibility   = View.GONE
        binding.layoutNoPermission.visibility = View.GONE
        binding.layoutError.visibility     = View.GONE
    }

    private fun showPermissionDenied() {
        binding.progressBar.visibility     = View.GONE
        binding.layoutContent.visibility   = View.GONE
        binding.layoutNoPermission.visibility = View.VISIBLE
        binding.layoutError.visibility     = View.GONE
    }

    private fun showError(message: String) {
        binding.progressBar.visibility     = View.GONE
        binding.layoutContent.visibility   = View.GONE
        binding.layoutNoPermission.visibility = View.GONE
        binding.layoutError.visibility     = View.VISIBLE
        binding.tvErrorMessage.text        = message
    }

    private fun showSignalData(data: SignalData) {
        binding.progressBar.visibility     = View.GONE
        binding.layoutNoPermission.visibility = View.GONE
        binding.layoutError.visibility     = View.GONE
        binding.layoutContent.visibility   = View.VISIBLE

        // ── Current Network card ──────────────────────────────────────────────
        binding.tvOperatorName.text = data.operatorName ?: getString(R.string.value_unavailable)
        binding.tvNetworkType.text  = data.networkType  ?: getString(R.string.value_unavailable)
        binding.tvSignalStrength.text = data.signalStrengthDbm
            ?.let { "$it dBm" }
            ?: getString(R.string.value_unavailable)

        // ── LTE Information card ──────────────────────────────────────────────
        binding.tvRsrp.text = data.rsrp?.let { "$it dBm" } ?: getString(R.string.value_unavailable)
        binding.tvRsrq.text = data.rsrq?.let { "$it dB" }  ?: getString(R.string.value_unavailable)
        binding.tvSinr.text = data.sinr?.let { "$it dB" }  ?: getString(R.string.value_unavailable)

        // ── 5G NR section (visible only when NR data is present) ─────────────
        val hasNrData = data.nrSsRsrp != null || data.nrSsRsrq != null || data.nrSsSinr != null
        binding.cardNr.visibility = if (hasNrData) View.VISIBLE else View.GONE
        binding.tvNrRsrp.text = data.nrSsRsrp?.let { "$it dBm" } ?: getString(R.string.value_unavailable)
        binding.tvNrRsrq.text = data.nrSsRsrq?.let { "$it dB" }  ?: getString(R.string.value_unavailable)
        binding.tvNrSinr.text = data.nrSsSinr?.let { "$it dB" }  ?: getString(R.string.value_unavailable)

        // ── Device Information card ───────────────────────────────────────────
        binding.tvCellId.text = data.cellId?.toString() ?: getString(R.string.value_unavailable)
        binding.tvMcc.text    = data.mcc ?: getString(R.string.value_unavailable)
        binding.tvMnc.text    = data.mnc ?: getString(R.string.value_unavailable)

        // ── Status card ───────────────────────────────────────────────────────
        binding.tvLastUpdated.text = timeFormat.format(Date(data.timestampMs))
        renderSignalQuality(data.signalQuality)
    }

    /**
     * Renders the signal quality badge with the appropriate label and colour.
     */
    private fun renderSignalQuality(quality: SignalQuality) {
        binding.tvSignalQuality.text = quality.label
        try {
            val color = Color.parseColor(quality.colorHex)
            binding.tvSignalQuality.setTextColor(color)
            binding.viewQualityIndicator.setBackgroundColor(color)
        } catch (e: IllegalArgumentException) {
            // Fallback — should never happen since colorHex values are constants
        }
    }
}
