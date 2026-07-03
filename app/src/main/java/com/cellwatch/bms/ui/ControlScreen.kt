package com.cellwatch.bms.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cellwatch.bms.model.BmsState
import com.cellwatch.bms.model.Protocol
import com.cellwatch.bms.ui.theme.TextDim

@Composable
fun ControlScreen(
    state: BmsState,
    onChargeToggle: (Boolean) -> Unit,
    onDischargeToggle: (Boolean) -> Unit,
    onAutoBalanceToggle: (Boolean) -> Unit,
    onHeatingToggle: (Boolean) -> Unit
) {
    val controlsEnabled = state.connected && state.protocol == Protocol.JBD

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        if (!state.connected) {
            Text(
                "Connect to a BMS from the RT tab to enable controls.",
                color = TextDim,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        } else if (state.protocol != Protocol.JBD) {
            Text(
                "Switch controls are currently implemented for JBD-protocol boards only.",
                color = TextDim,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleCard(
                title = "Charge Switch",
                checked = state.chargeFetOn == true,
                enabled = controlsEnabled,
                modifier = Modifier.weight(1f),
                onToggle = onChargeToggle
            )
            ToggleCard(
                title = "Discharge Switch",
                checked = state.dischargeFetOn == true,
                enabled = controlsEnabled,
                modifier = Modifier.weight(1f),
                onToggle = onDischargeToggle
            )
        }

        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))

        ToggleCard(
            title = "AutoBalance",
            checked = state.autoBalanceEnabled,
            enabled = state.connected,
            modifier = Modifier.fillMaxWidth(),
            onToggle = onAutoBalanceToggle
        )

        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))

        ToggleCard(
            title = "Heating state",
            checked = state.heatingOn,
            enabled = state.connected && state.heatingSupported,
            modifier = Modifier.fillMaxWidth(),
            onToggle = onHeatingToggle
        )
        if (state.connected && !state.heatingSupported) {
            Text(
                "This BMS isn't reporting a heating circuit — control disabled.",
                color = TextDim,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
