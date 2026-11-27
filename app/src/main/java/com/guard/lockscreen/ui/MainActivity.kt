package com.guard.lockscreen.ui

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.guard.lockscreen.R
import com.guard.lockscreen.databinding.ActivityMainBinding
import com.guard.lockscreen.model.CaptureRecord
import com.guard.lockscreen.receiver.LockAdminReceiver
import com.guard.lockscreen.receiver.ScreenWakeReceiver
import com.guard.lockscreen.service.ScreenGuardCaptureService
import com.guard.lockscreen.util.CaptureStorage
import com.guard.lockscreen.util.GuardPreferences

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: CaptureAdapter
    private var screenReceiver: ScreenWakeReceiver? = null

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        refreshUiStates()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupModeRadioGroup()
        setupGalleryList()
        setupActionButtons()
        registerScreenReceiverIfNeeded()
        refreshUiStates()
    }

    override fun onResume() {
        super.onResume()
        refreshUiStates()
    }

    private fun setupModeRadioGroup() {
        when (GuardPreferences.getTriggerMode(this)) {
            GuardPreferences.MODE_SCREEN_ON_AND_FAILED -> binding.rbScreenOn.isChecked = true
            else -> binding.rbFailedOnly.isChecked = true
        }

        binding.rgTriggerMode.setOnCheckedChangeListener { _, checkedId ->
            val mode = if (checkedId == R.id.rbScreenOn) {
                GuardPreferences.MODE_SCREEN_ON_AND_FAILED
            } else {
                GuardPreferences.MODE_FAILED_UNLOCK_ONLY
            }
            GuardPreferences.setTriggerMode(this, mode)
        }
    }

    private fun setupGalleryList() {
        adapter = CaptureAdapter(
            items = emptyList(),
            onShareClick = { record -> shareCapture(record) },
            onDeleteClick = { record -> deleteCapture(record) }
        )
        binding.rvCaptures.layoutManager = LinearLayoutManager(this)
        binding.rvCaptures.adapter = adapter
    }

    private fun setupActionButtons() {
        binding.btnDeviceAdmin.setOnClickListener {
            val adminComponent = ComponentName(this, LockAdminReceiver::class.java)
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "تفعيل مسؤول الجهاز لرصد محاولات فتح القفل الخاطئة والتقاط صورة فورية."
                )
            }
            startActivity(intent)
        }

        binding.btnPermissions.setOnClickListener {
            val needed = mutableListOf(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            val missing = needed.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isEmpty()) {
                Toast.makeText(this, "جميع الأذونات الأساسية مفعّلة ✓", Toast.LENGTH_SHORT).show()
            } else {
                permissionsLauncher.launch(missing.toTypedArray())
            }
        }

        binding.btnBatteryOptimization.setOnClickListener {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                    if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:$packageName")
                        }
                        startActivity(intent)
                    } else {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        binding.btnTestCapture.setOnClickListener {
            if (!hasCameraPermission()) {
                Toast.makeText(this, getString(R.string.msg_camera_perm_required), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Toast.makeText(this, getString(R.string.msg_capture_started), Toast.LENGTH_SHORT).show()
            ScreenGuardCaptureService.triggerCapture(this, "manual_test")
            binding.root.postDelayed({ refreshCapturesList() }, 1800L)
        }
    }

    private fun registerScreenReceiverIfNeeded() {
        if (screenReceiver == null) {
            screenReceiver = ScreenWakeReceiver()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            registerReceiver(screenReceiver, filter)
        }
    }

    private fun refreshUiStates() {
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(this, LockAdminReceiver::class.java)
        val isAdminActive = dpm.isAdminActive(adminComponent)
        binding.btnDeviceAdmin.text = if (isAdminActive) {
            getString(R.string.admin_active)
        } else {
            getString(R.string.btn_enable_admin)
        }

        binding.tvStatusBanner.text = GuardPreferences.getLastStatus(this)
        refreshCapturesList()
    }

    private fun refreshCapturesList() {
        val list = CaptureStorage.listCaptures(this)
        adapter.updateItems(list)
        if (list.isEmpty()) {
            binding.tvEmptyCaptures.visibility = View.VISIBLE
            binding.rvCaptures.visibility = View.GONE
        } else {
            binding.tvEmptyCaptures.visibility = View.GONE
            binding.rvCaptures.visibility = View.VISIBLE
        }
    }

    private fun shareCapture(record: CaptureRecord) {
        try {
            val uri = FileProvider.getUriForFile(
                this,
                "${applicationContext.packageName}.fileprovider",
                record.file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "لقطة حارس قفل الشاشة (${record.reasonLabel}) - ${record.formattedDateTime}"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.btn_share)))
        } catch (_: Exception) {
            Toast.makeText(this, "تعذر مشاركة الصورة", Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteCapture(record: CaptureRecord) {
        if (record.file.exists() && record.file.delete()) {
            refreshCapturesList()
            Toast.makeText(this, getString(R.string.msg_photo_deleted), Toast.LENGTH_SHORT).show()
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        screenReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        screenReceiver = null
        super.onDestroy()
    }
}