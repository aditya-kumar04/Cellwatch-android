package com.cellwatch.bms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cellwatch.bms.ble.BleController
import com.cellwatch.bms.ble.ScannedDevice
import com.cellwatch.bms.model.Protocol
import com.cellwatch.bms.ui.theme.BgPanel
import com.cellwatch.bms.ui.theme.BgPanelRaised
import com.cellwatch.bms.ui.theme.BgVoid
import com.cellwatch.bms.ui.theme.Copper
import com.cellwatch.bms.ui.theme.Green
import com.cellwatch.bms.ui.theme.Red
import com.cellwatch.bms.ui.theme.TextDim
import com.cellwatch.bms.ui.theme.TextPrimary

@Composable
fun AppRoot(
    controller: BleController,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit
) {
    val state by controller.state.collectAsState()
    val scanResults by controller.scanResults.collectAsState()
    val scanning by controller.scanning.collectAsState()

    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var showDevicePicker by remember { mutableStateOf(false) }
    var selectedProtocol by remember { mutableStateOf(Protocol.JBD) }

    Scaffold(
        containerColor = BgVoid,
        topBar = {
            TopBar(
                connected = state.connected,
                connecting = state.connecting,
                deviceName = state.deviceName,
                selectedProtocol = selectedProtocol,
                onProtocolChange = { selectedProtocol = it },
                onConnectClick = {
                    when {
                        state.connected || state.connecting -> controller.disconnect()
                        !hasPermissions -> onRequestPermissions()
                        else -> {
                            showDevicePicker = true
                            controller.startScan()
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = BgPanel) {
                val tabs = listOf(
                    Triple("RT", Icons.Filled.Speed, 0),
                    Triple("Control", Icons.Filled.Tune, 1),
                    Triple("Parameter", Icons.Filled.Settings, 2)
                )
                tabs.forEach { (label, icon, idx) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Copper,
                            selectedTextColor = Copper,
                            indicatorColor = BgPanelRaised,
                            unselectedIconColor = TextDim,
                            unselectedTextColor = TextDim
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(BgVoid)
        ) {
            when (selectedTab) {
                0 -> RtScreen(state)
                1 -> ControlScreen(
                    state = state,
                    onChargeToggle = controller::setChargeFet,
                    onDischargeToggle = controller::setDischargeFet,
                    onAutoBalanceToggle = controller::setAutoBalance,
                    onHeatingToggle = controller::setHeating
                )
                2 -> ParameterScreen(state)
            }
        }
    }

    if (showDevicePicker) {
        DevicePickerDialog(
            devices = scanResults,
            scanning = scanning,
            onSelect = { device ->
                controller.connect(device, selectedProtocol)
                showDevicePicker = false
            },
            onDismiss = {
                showDevicePicker = false
                controller.stopScan()
            }
        )
    }
}

@Composable
private fun TopBar(
    connected: Boolean,
    connecting: Boolean,
    deviceName: String,
    selectedProtocol: Protocol,
    onProtocolChange: (Protocol) -> Unit,
    onConnectClick: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(BgPanel)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CELLWATCH", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dotColor = if (connected) Green else TextDim
                    Box(
                        Modifier
                            .padding(end = 6.dp)
                            .size(8.dp)
                            .background(dotColor, RoundedCornerShape(50))
                    )
                    Text(
                        when {
                            connecting -> "Connecting…"
                            connected -> deviceName
                            else -> "Disconnected"
                        },
                        color = TextDim,
                        fontSize = 11.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    TextButton(onClick = { menuOpen = true }) {
                        Text(selectedProtocol.name, color = TextDim, fontSize = 12.sp)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        Protocol.values().forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                onProtocolChange(p)
                                menuOpen = false
                            })
                        }
                    }
                }
                Button(
                    onClick = onConnectClick,
                    colors = if (connected || connecting)
                        ButtonDefaults.buttonColors(containerColor = BgPanelRaised, contentColor = Red)
                    else
                        ButtonDefaults.buttonColors(containerColor = Copper, contentColor = BgVoid)
                ) {
                    if (connecting) {
                        CircularProgressIndicator(Modifier.height(14.dp), color = BgVoid, strokeWidth = 2.dp)
                    } else {
                        Text(if (connected) "Disconnect" else "Connect", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicePickerDialog(
    devices: List<ScannedDevice>,
    scanning: Boolean,
    onSelect: (ScannedDevice) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgPanel,
        title = { Text(if (scanning) "Scanning…" else "Select a device", color = TextPrimary) },
        text = {
            if (devices.isEmpty()) {
                Text(
                    if (scanning) "Looking for nearby BLE devices…" else "No devices found yet.",
                    color = TextDim,
                    fontSize = 13.sp
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(devices) { d ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(d) }
                                .padding(vertical = 10.dp)
                        ) {
                            Column {
                                Text(d.name, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(d.address, color = TextDim, fontSize = 11.sp)
                            }
                        }
                        androidx.compose.material3.Divider(color = BgVoid)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextDim) }
        }
    )
}
