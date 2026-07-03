package com.cellwatch.bms.model

data class CellReading(
    val voltage: Double,
    val balancing: Boolean = false
)

data class Alert(
    val key: String,
    val level: String,      // "warn" or "danger"
    val message: String,
    val time: String
)

enum class Protocol { JBD, DALY }

data class BmsState(
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val deviceName: String = "Not Connected",
    val protocol: Protocol = Protocol.JBD,

    val totalVoltage: Double? = null,
    val current: Double? = null,
    val soc: Int? = null,
    val remainingAh: Double? = null,
    val nominalAh: Double? = null,
    val cycles: Int? = null,

    val cells: List<CellReading> = emptyList(),
    val temps: List<Double> = emptyList(),

    val chargeFetOn: Boolean? = null,
    val dischargeFetOn: Boolean? = null,
    val balancingActive: Boolean = false,
    val autoBalanceEnabled: Boolean = false,
    val heatingOn: Boolean = false,
    val heatingSupported: Boolean = false,

    val protectionActive: Boolean = false,
    val protectionFlags: List<String> = emptyList(),

    val alerts: List<Alert> = emptyList(),
    val log: List<String> = emptyList()
) {
    val power: Double?
        get() = if (totalVoltage != null && current != null) totalVoltage * current else null

    val avgCellVoltage: Double?
        get() = if (cells.isNotEmpty()) cells.map { it.voltage }.average() else null

    val maxCellVoltage: Double?
        get() = cells.maxOfOrNull { it.voltage }

    val minCellVoltage: Double?
        get() = cells.minOfOrNull { it.voltage }

    val pressureDiff: Double?
        get() {
            val hi = maxCellVoltage ?: return null
            val lo = minCellVoltage ?: return null
            return hi - lo
        }
}
