package com.cellwatch.bms.protocol

import com.cellwatch.bms.model.BmsState
import com.cellwatch.bms.model.CellReading
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * JBD / Overkill Solar "Smart BMS" UART-over-BLE protocol.
 * Frame: 0xDD, cmd, register, length, ...payload, checksumHi, checksumLo, 0x77
 * This is the most widely documented BMS BLE protocol and works across most
 * JBD-based rebrands (Overkill Solar, many generic "Smart BMS" Android apps).
 */
class JbdProtocol {
    val serviceUuid: String = "0000ff00-0000-1000-8000-00805f9b34fb"
    val notifyUuid: String = "0000ff01-0000-1000-8000-00805f9b34fb"
    val writeUuid: String = "0000ff02-0000-1000-8000-00805f9b34fb"

    private fun frame(cmd: Int, register: Int, data: IntArray = IntArray(0)): ByteArray {
        val length = data.size
        var sum = register + length
        data.forEach { sum += it }
        val chk = (0x10000 - sum) and 0xFFFF
        val out = mutableListOf(0xDD, cmd, register, length)
        data.forEach { out.add(it and 0xFF) }
        out.add((chk shr 8) and 0xFF)
        out.add(chk and 0xFF)
        out.add(0x77)
        return ByteArray(out.size) { out[it].toByte() }
    }

    fun reqBasicInfo(): ByteArray = frame(0xA5, 0x03)
    fun reqCellVoltages(): ByteArray = frame(0xA5, 0x04)

    fun pollRequests(): List<ByteArray> = listOf(reqBasicInfo(), reqCellVoltages())

    /** mode byte: bit0 = discharge FET off, bit1 = charge FET off */
    fun mosControlFrame(chargeOn: Boolean, dischargeOn: Boolean): ByteArray {
        var mode = 0
        if (!dischargeOn) mode = mode or 0x01
        if (!chargeOn) mode = mode or 0x02
        return frame(0x5A, 0xE1, intArrayOf(mode))
    }

    /**
     * Consumes bytes from the buffer, extracting any complete 0xDD..0x77 frames
     * and invoking onFrame for each. Returns the unconsumed remainder (partial frame).
     */
    fun consume(buffer: ByteArray, onFrame: (ByteArray) -> Unit): ByteArray {
        var buf = buffer
        var start = buf.indexOf(0xDD.toByte())
        while (start != -1) {
            val end = indexOfFrom(buf, 0x77.toByte(), start + 4)
            if (end == -1) return buf.copyOfRange(start, buf.size)
            val f = buf.copyOfRange(start, end + 1)
            if (f.size >= 7) onFrame(f)
            buf = buf.copyOfRange(end + 1, buf.size)
            start = buf.indexOf(0xDD.toByte())
        }
        return buf
    }

    private fun indexOfFrom(arr: ByteArray, value: Byte, from: Int): Int {
        if (from >= arr.size) return -1
        for (i in from until arr.size) if (arr[i] == value) return i
        return -1
    }

    fun parseFrame(f: ByteArray, state: BmsState): BmsState {
        if (f.size < 7) return state
        val cmd = f[1].toInt() and 0xFF
        val status = f[2].toInt() and 0xFF
        val len = f[3].toInt() and 0xFF
        if (status != 0x00) return state
        if (f.size < 4 + len) return state
        val payload = f.copyOfRange(4, 4 + len)
        if (payload.isEmpty()) return state
        val bb = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)

        return when (cmd) {
            0x03 -> {
                if (payload.size < 23) return state
                val voltage = (bb.getShort(0).toInt() and 0xFFFF) * 0.01
                val current = bb.getShort(2) * 0.01
                val remainAh = (bb.getShort(4).toInt() and 0xFFFF) * 0.01
                val nomAh = (bb.getShort(6).toInt() and 0xFFFF) * 0.01
                val cycles = bb.getShort(8).toInt() and 0xFFFF
                val protBits = bb.getShort(16).toInt() and 0xFFFF
                val soc = payload[19].toInt() and 0xFF
                val fetByte = payload[20].toInt() and 0xFF
                val numTemps = payload[22].toInt() and 0xFF
                val temps = mutableListOf<Double>()
                for (k in 0 until numTemps) {
                    val off = 23 + k * 2
                    if (off + 1 < payload.size) {
                        val raw = bb.getShort(off).toInt() and 0xFFFF
                        temps.add(raw / 10.0 - 273.15)
                    }
                }
                state.copy(
                    totalVoltage = voltage,
                    current = current,
                    remainingAh = remainAh,
                    nominalAh = nomAh,
                    cycles = cycles,
                    soc = soc,
                    chargeFetOn = (fetByte and 0x01) != 0,
                    dischargeFetOn = (fetByte and 0x02) != 0,
                    temps = temps,
                    protectionActive = protBits != 0,
                    protectionFlags = decodeProtection(protBits)
                )
            }
            0x04 -> {
                val n = payload.size / 2
                if (n == 0) return state
                val cells = mutableListOf<CellReading>()
                for (k in 0 until n) {
                    val mv = bb.getShort(k * 2).toInt() and 0xFFFF
                    cells.add(CellReading(mv * 0.001))
                }
                state.copy(cells = cells)
            }
            else -> state
        }
    }

    private fun decodeProtection(bits: Int): List<String> {
        val map = listOf(
            0 to "Cell overvoltage protection",
            1 to "Cell undervoltage protection",
            2 to "Pack overvoltage protection",
            3 to "Pack undervoltage protection",
            4 to "Charging over-temperature",
            5 to "Charging under-temperature",
            6 to "Discharging over-temperature",
            7 to "Discharging under-temperature",
            8 to "Charging overcurrent",
            9 to "Discharging overcurrent",
            10 to "Short circuit protection",
            11 to "Front-end IC error",
            12 to "Charge/discharge MOS locked"
        )
        return map.filter { (bit, _) -> (bits shr bit) and 1 == 1 }.map { it.second }
    }
}
