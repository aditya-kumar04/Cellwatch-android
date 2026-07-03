package com.cellwatch.bms

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.cellwatch.bms.ble.BleController
import com.cellwatch.bms.ui.AppRoot
import com.cellwatch.bms.ui.theme.CellWatchTheme

class MainActivity : ComponentActivity() {

    private lateinit var controller: BleController

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private fun hasAllPermissions(): Boolean =
        requiredPermissions().all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = BleController(applicationContext)

        var permissionsGranted by mutableStateOf(hasAllPermissions())

        val permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            permissionsGranted = results.values.all { it }
            if (permissionsGranted) {
                controller.startScan()
            }
        }

        setContent {
            CellWatchTheme {
                AppRoot(
                    controller = controller,
                    hasPermissions = permissionsGranted,
                    onRequestPermissions = { permissionLauncher.launch(requiredPermissions()) }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.disconnect()
    }
}
