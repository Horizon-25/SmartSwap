package com.horizon.smartswap

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.horizon.smartswap.databinding.ActivityTransferBinding
import com.horizon.smartswap.engine.*
import com.horizon.smartswap.utils.PermissionHelper
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.*
import rikka.shizuku.Shizuku

class TransferActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_WIFI_SEND_FILES      = "wifi_send_files"
        const val MODE_WIFI_RECEIVE_FILES   = "wifi_receive_files"
        const val MODE_WIFI_SEND_BACKUP     = "wifi_send_backup"
        const val MODE_WIFI_RECEIVE_BACKUP  = "wifi_receive_backup"
    }

    private lateinit var binding: ActivityTransferBinding
    private lateinit var mode: String
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val selectedUris = mutableListOf<Uri>()
    private var pendingBackupMode = false
    private var pendingBackupApks = false
    private var pendingBackupData = false

    // Callback for when Shizuku permission is granted while waiting for app data choice
    private var pendingBackupAfterShizukuPermission: (() -> Unit)? = null

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == 1234 && grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingBackupAfterShizukuPermission?.invoke()
        }
    }

    private val filePicker = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris.clear()
            selectedUris.addAll(uris)
            setStatus("${uris.size} file(s) selected. Tap Start.")
            binding.btnAction.isEnabled = true
        }
    }

    private val qrScanner = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            val parts = result.contents.split(":")
            if (parts.size == 2) {
                val ip = parts[0]
                val port = parts[1].toIntOrNull() ?: WirelessEngine.DEFAULT_PORT
                if (pendingBackupMode) {
                    startWifiBackupSend(ip, port, pendingBackupApks, pendingBackupData)
                } else {
                    startWifiSend(ip, port)
                }
            } else {
                setStatus("Invalid QR code. Try again.")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTransferBinding.inflate(layoutInflater)
        setContentView(binding.root)

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_WIFI_RECEIVE_FILES
        binding.tvTitle.text = titleForMode(mode)
        binding.btnBack.setOnClickListener { finish() }

        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)

        PermissionHelper.requestStoragePermissions(this) { setupMode() }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        PermissionHelper.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    private fun setupMode() {
        when (mode) {
            MODE_WIFI_SEND_FILES -> {
                setStatus("Select files, then scan the QR code shown on the receiver device.")
                binding.btnPickFiles.visibility = View.VISIBLE
                binding.btnAction.text = "Scan Receiver QR"
                binding.btnAction.isEnabled = false
                binding.btnPickFiles.setOnClickListener { filePicker.launch(arrayOf("*/*")) }
                binding.btnAction.setOnClickListener { launchQrScanner() }
            }

            MODE_WIFI_RECEIVE_FILES -> setupWifiReceiver(isBackup = false)

            MODE_WIFI_SEND_BACKUP -> {
                setStatus("Tap Start — you will be asked about app backup options.")
                binding.btnAction.text = "Start Backup"
                binding.btnAction.setOnClickListener { askBackupOptions(sending = true) }
            }

            MODE_WIFI_RECEIVE_BACKUP -> setupWifiReceiver(isBackup = true)
        }
    }

    // ── Wi‑Fi operations ──────────────────────────────────────────────────────

    private fun setupWifiReceiver(isBackup: Boolean) {
        val ip = WirelessEngine.getLocalIpAddress(this)
        if (ip == null) {
            setStatus(getString(R.string.no_wifi))
            binding.btnAction.visibility = View.GONE
            return
        }
        val port = WirelessEngine.DEFAULT_PORT
        val address = "$ip:$port"
        binding.ivQrCode.setImageBitmap(QrCodeManager.generateQr(address, 512))
        binding.tvIpAddress.text = address
        binding.cardQr.visibility = View.VISIBLE
        binding.btnAction.text = getString(R.string.start_receiving)
        setStatus(getString(R.string.waiting_for_sender))

        binding.btnAction.setOnClickListener {
            binding.btnAction.isEnabled = false
            showProgress()
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    WirelessEngine.startReceiver(this@TransferActivity, port, isBackup) { done, total, name ->
                        launch(Dispatchers.Main) { updateProgress(done, total, name) }
                    }
                }
                hideProgress()
                binding.btnAction.isEnabled = true
                setStatus(if (success) getString(R.string.transfer_complete) else getString(R.string.transfer_failed))
            }
        }
    }

    private fun startWifiSend(ip: String, port: Int) {
        showProgress()
        setStatus("Connecting to $ip...")
        binding.btnAction.isEnabled = false
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                WirelessEngine.sendFiles(this@TransferActivity, selectedUris, ip, port) { done, total, name ->
                    launch(Dispatchers.Main) { updateProgress(done, total, name) }
                }
            }
            hideProgress()
            binding.btnAction.isEnabled = true
            setStatus(if (success) getString(R.string.transfer_complete) else getString(R.string.transfer_failed))
        }
    }

    private fun startWifiBackupSend(ip: String, port: Int, includeApks: Boolean, includeAppData: Boolean) {
        showProgress()
        setStatus("Connecting to $ip...")
        binding.btnAction.isEnabled = false
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                WirelessEngine.sendFullBackup(this@TransferActivity, ip, port, includeApks, includeAppData) { done, total, name ->
                    launch(Dispatchers.Main) { updateProgress(done, total, name) }
                }
            }
            hideProgress()
            binding.btnAction.isEnabled = true
            setStatus(if (success) getString(R.string.transfer_complete) else getString(R.string.transfer_failed))
        }
    }

    // ── Backup option dialogs ─────────────────────────────────────────────────

    private fun askBackupOptions(sending: Boolean) {
        if (!sending) {
            setupWifiReceiver(isBackup = true)
            return
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.include_apks_title))
            .setMessage(getString(R.string.include_apks_msg))
            .setPositiveButton(getString(R.string.yes)) { _, _ -> askAppData(includeApks = true) }
            .setNegativeButton(getString(R.string.no))  { _, _ -> askAppData(includeApks = false) }
            .show()
    }

    private fun askAppData(includeApks: Boolean) {
        when {
            !ShizukuHelper.isAvailable() -> {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.shizuku_unavailable_title))
                    .setMessage(getString(R.string.shizuku_unavailable_msg))
                    .setPositiveButton(getString(R.string.skip_continue)) { _, _ ->
                        proceedWithBackup(includeApks, includeAppData = false)
                    }
                    .setNegativeButton(getString(R.string.cancel)) { _, _ -> }
                    .show()
            }
            !ShizukuHelper.hasPermission() -> {
                AlertDialog.Builder(this)
                    .setTitle("Shizuku Permission Required")
                    .setMessage("To include app data, SmartSwap needs Shizuku permission.\n\nPlease grant it on the next screen.")
                    .setPositiveButton("Request Permission") { _, _ ->
                        pendingBackupAfterShizukuPermission = {
                            askAppDataConfirmation(includeApks)
                        }
                        ShizukuHelper.requestPermission(1234)
                    }
                    .setNegativeButton(getString(R.string.skip_continue)) { _, _ ->
                        proceedWithBackup(includeApks, includeAppData = false)
                    }
                    .show()
            }
            else -> {
                askAppDataConfirmation(includeApks)
            }
        }
    }

    private fun askAppDataConfirmation(includeApks: Boolean) {
        AlertDialog.Builder(this)
            .setTitle("Include app data?")
            .setMessage("Include app data (game saves, settings)?")
            .setPositiveButton(getString(R.string.yes)) { _, _ -> proceedWithBackup(includeApks, includeAppData = true) }
            .setNegativeButton(getString(R.string.no))  { _, _ -> proceedWithBackup(includeApks, includeAppData = false) }
            .show()
    }

    private fun proceedWithBackup(includeApks: Boolean, includeAppData: Boolean) {
        pendingBackupMode = true
        pendingBackupApks = includeApks
        pendingBackupData = includeAppData
        launchQrScanner()
    }

    private fun launchQrScanner() {
        qrScanner.launch(ScanOptions().apply {
            setPrompt("Scan QR code shown on the receiver device")
            setBeepEnabled(true)
            setOrientationLocked(false)
        })
    }

    // ── UI helpers ────────────────────────────────────────────────────────────

    private fun setStatus(msg: String) { binding.tvStatus.text = msg }

    private fun showProgress() {
        binding.progressBar.visibility = View.VISIBLE
        binding.progressBar.progress = 0
        binding.tvProgressDetail.visibility = View.VISIBLE
        binding.btnCancel.visibility = View.VISIBLE
        binding.btnCancel.setOnClickListener {
            scope.coroutineContext.cancelChildren()
            finish()
        }
    }

    private fun hideProgress() {
        binding.progressBar.visibility = View.GONE
        binding.tvProgressDetail.visibility = View.GONE
        binding.btnCancel.visibility = View.GONE
    }

    private fun updateProgress(done: Long, total: Long, currentFile: String) {
        val pct = if (total > 0) (done * 100 / total).toInt() else 0
        binding.progressBar.progress = pct
        binding.tvProgressDetail.text = "$pct%  —  $currentFile"
        setStatus("Transferring... $pct%")
    }

    private fun titleForMode(m: String) = when (m) {
        MODE_WIFI_SEND_FILES      -> "Send Files (Wi‑Fi)"
        MODE_WIFI_RECEIVE_FILES   -> "Receive Files (Wi‑Fi)"
        MODE_WIFI_SEND_BACKUP     -> "Send Full Backup (Wi‑Fi)"
        MODE_WIFI_RECEIVE_BACKUP  -> "Receive Full Backup (Wi‑Fi)"
        else -> "Transfer"
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        scope.cancel()
    }
}