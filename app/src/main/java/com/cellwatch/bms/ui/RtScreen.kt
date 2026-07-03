package com.cellwatch.bms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cellwatch.bms.model.BmsState
import com.cellwatch.bms.model.CellReading
import com.cellwatch.bms.ui.theme.Amber
import com.cellwatch.bms.ui.theme.BgPanel
import com.cellwatch.bms.ui.theme.Border
import com.cellwatch.bms.ui.theme.Cyan
import com.cellwatch.bms.ui.theme.Red
import com.cellwatch.bms.ui.theme.TextDim
import com.cellwatch.bms.ui.theme.TextFaint
import com.cellwatch.bms.ui.theme.TextPrimary
import java.util.Locale

private fun fmt(v: Double?, digits: Int): String =
    if (v == null) "--" else String.format(Locale.US, "%.${digits}f", v)

@Composable
fun RtScreen(state: BmsState) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        BigVoltagePill(state)
        Spacer12()
        StatusRow(state)
        Spacer12()
        MetricsGrid(state)
        Spacer12()
        CollapsibleSection("Temperature", startExpanded = true) { TemperatureList(state.temps) }
        Spacer12()
        CollapsibleSection("Single voltage information", startExpanded = true) { CellVoltageList(state.cells) }
        Spacer12()
    }
}

@Composable
private fun Spacer12() = androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 6.dp))

@Composable
private fun BigVoltagePill(state: BmsState) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(BgPanel, RoundedCornerShape(999.dp))
            .border(1.dp, Border, RoundedCornerShape(999.dp))
            .padding(vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val label = if (state.connected) state.deviceName else "Not Connected"
        Text(label, color = TextDim, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 6.dp))
        Text(
            if (state.totalVoltage != null) "${fmt(state.totalVoltage, 2)} V" else "—",
            color = TextPrimary,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun StatusRow(state: BmsState) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(BgPanel, RoundedCornerShape(12.dp))
            .border(1.dp, Border, RoundedCornerShape(12.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            StatusChip("ChgMos", state.chargeFetOn == true, warn = state.chargeFetOn == false && state.connected)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 10.dp))
            StatusChip("DisMos", state.dischargeFetOn == true, warn = state.dischargeFetOn == false && state.connected)
        }
        Column(horizontalAlignment = Alignment.End) {
            StatusChip("Balance", state.balancingActive)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 10.dp))
            StatusChip("Protection", state.protectionActive, warn = state.protectionActive)
        }
    }
}

@Composable
private fun MetricsGrid(state: BmsState) {
    PanelCard(title = "Pack Metrics") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("TotalVolt", fmt(state.totalVoltage, 1), "V", Modifier.weight(1f))
            MetricTile("Current", fmt(state.current, 1), "A", Modifier.weight(1f))
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("Power", fmt(state.power, 0), "W", Modifier.weight(1f))
            MetricTile("AveVol", fmt(state.avgCellVoltage, 3), "V", Modifier.weight(1f))
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("VolHigh", fmt(state.maxCellVoltage, 3), "V", Modifier.weight(1f))
            MetricTile("VolLow", fmt(state.minCellVoltage, 3), "V", Modifier.weight(1f))
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("PressureDiff", fmt(state.pressureDiff?.times(1000), 0), "mV", Modifier.weight(1f))
            MetricTile("Cycle-Index", state.cycles?.toString() ?: "--", "", Modifier.weight(1f))
        }
    }
}

@Composable
private fun TemperatureList(temps: List<Double>) {
    if (temps.isEmpty()) {
        Text("No temperature sensors reporting", color = TextFaint, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        return
    }
    Column {
        temps.forEachIndexed { idx, t ->
            val color = if (t >= 60) Red else if (t >= 45) Amber else Cyan
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("T${idx + 1}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text(
                    String.format(Locale.US, "%.1f °C", t),
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CellVoltageList(cells: List<CellReading>) {
    if (cells.isEmpty()) {
        Text("No cell data yet", color = TextFaint, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        return
    }
    val maxV = cells.maxOf { it.voltage }
    val minV = cells.minOf { it.voltage }
    Column {
        cells.forEachIndexed { idx, c ->
            val flagged = (c.voltage == maxV || c.voltage == minV) && (maxV - minV) >= 0.05
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Cell ${idx + 1}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text(
                    String.format(Locale.US, "%.3f V", c.voltage),
                    color = if (flagged) Amber else TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
