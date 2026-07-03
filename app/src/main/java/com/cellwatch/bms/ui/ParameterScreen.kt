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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cellwatch.bms.model.BmsState
import com.cellwatch.bms.ui.theme.Red
import com.cellwatch.bms.ui.theme.TextDim
import com.cellwatch.bms.ui.theme.TextFaint
import com.cellwatch.bms.ui.theme.TextPrimary
import java.util.Locale

@Composable
fun ParameterScreen(state: BmsState) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            "Read-only for now — editing protection thresholds needs care per device, " +
                "see the README before this ships write support.",
            color = TextDim,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        CollapsibleSection("Basic Information", startExpanded = true) {
            InfoRow("Nominal capacity", valueOrDash(state.nominalAh, "Ah", 2))
            InfoRow("Remaining capacity", valueOrDash(state.remainingAh, "Ah", 2))
            InfoRow("Cycle count", state.cycles?.toString() ?: "—")
            InfoRow("Cell count", if (state.cells.isNotEmpty()) state.cells.size.toString() else "—")
            InfoRow("Temp sensors", if (state.temps.isNotEmpty()) state.temps.size.toString() else "—")
            InfoRow("Protocol", state.protocol.name)
        }

        Spacer()

        CollapsibleSection("Protect Param") {
            if (!state.connected) {
                Text("Connect to a BMS to read live protection status.", color = TextFaint, fontSize = 12.sp)
            } else if (state.protectionFlags.isEmpty()) {
                InfoRow("Status", "No protection flags active", valueColor = TextPrimary)
            } else {
                state.protectionFlags.forEach { flag ->
                    InfoRow("Triggered", flag, valueColor = Red)
                }
            }
            Text(
                "Numeric OVP/UVP/OCP thresholds require reading the BMS's EEPROM register map, " +
                    "which varies by firmware — not decoded in this build.",
                color = TextFaint,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer()

        CollapsibleSection("Current Settings") {
            InfoRow("Live current", valueOrDash(state.current, "A", 2))
            InfoRow("Live power", valueOrDash(state.power, "W", 0))
            Text(
                "Charge/discharge overcurrent cutoffs are stored in EEPROM and not yet exposed here.",
                color = TextFaint,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer()

        CollapsibleSection("Temperature Settings") {
            if (state.temps.isEmpty()) {
                Text("No sensors reporting.", color = TextFaint, fontSize = 12.sp)
            } else {
                state.temps.forEachIndexed { idx, t ->
                    InfoRow("T${idx + 1} live reading", String.format(Locale.US, "%.1f °C", t))
                }
            }
        }

        Spacer()

        CollapsibleSection("Capacity Voltage") {
            InfoRow("Pack voltage", valueOrDash(state.totalVoltage, "V", 2))
            InfoRow("Average cell", valueOrDash(state.avgCellVoltage, "V", 3))
            InfoRow("Max cell", valueOrDash(state.maxCellVoltage, "V", 3))
            InfoRow("Min cell", valueOrDash(state.minCellVoltage, "V", 3))
        }

        Spacer()
    }
}

private fun valueOrDash(v: Double?, unit: String, digits: Int): String =
    if (v == null) "—" else String.format(Locale.US, "%.${digits}f %s", v, unit)

@Composable
private fun Spacer() = androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 10.dp))

@Composable
private fun InfoRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = TextPrimary) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextDim, fontSize = 12.5.sp)
        Text(
            value,
            color = valueColor,
            fontSize = 12.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold
        )
    }
}
