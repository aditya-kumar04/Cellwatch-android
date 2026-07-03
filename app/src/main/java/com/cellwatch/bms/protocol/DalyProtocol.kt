package com.cellwatch.bms.protocol

import com.cellwatch.bms.model.BmsState
import com.cellwatch.bms.model.CellReading
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.TreeMap

/**
 * Daly Smart BMS UART-over-BLE protocol. Fixed 13-byte frames:
 * 0xA5, address, commandId, length(8), data[8], checksum
 * Daly rebrands vary more in GATT UUIDs than JBD boards do - if this doesn't
 * connect, use Custom mode and check the raw log.
 */
class DalyProtocol {
    val serviceUuid: String = "0000fff0-0000-1000-8000-00805f9b34fb"
    val notifyUuid: String = "0000fff1-0000-1000-8000-00805f9b34fb"
    val writeUuid: String = "0000fff2-0000-1000-8000-00805f9b34fb"

    private val cellFrames = TreeMap<Int, List<Double>>()

    fun reqFrame(cid: Int): ByteArray {
        val bytes = intArrayOf(0xA5, 0x40, cid, 0x08, 0, 0, 0, 0, 0, 0, 0, 0)
        var sum = 0
        bytes.forEach { sum += it }
        sum = sum and 0xFF
        val out = bytes.toMutableList()
        out.add(sum)
        return ByteArray(out.size) { out[it].toByte() }
    }

    fun pollRequests(): List<ByteArray> = listOf(0x90, 0x91, 0x92, 0x93, 0x94, 0x95).map { reqFrame(it) }

    fun consume(buffer: ByteArray, onFrame: (ByteArray) -> Unit): ByteArray {
        var buf = buffer
        while (buf.size >= 13) {
            val idx = buf.indexOf(0xA5.toByte())
            if (idx == -1) return ByteArray(0)
            if (idx > 0) buf = buf.copyOfRange(idx, buf.size)
            if (buf.size < 13) break
            val f = buf.copyOfRange(0, 13)
            onFrame(f)
            buf = buf.copyOfRange(13, buf.size)
        }
        return buf
    }

    fun resetCellAccumulator() {
        cellFrames.clear()
    }

    fun parseFrame(f: ByteArray, state: BmsState): BmsState {
        if (f.size < 13) return state
        val cid = f[2].toInt() and 0xFF
        val d = f.copyOfRange(4, 12)
        val bb = ByteBuffer.wrap(d).order(ByteOrder.BIG_ENDIAN)

        return when (cid) {
            0x90 -> {
                val voltage = (bb.getShort(0).toInt() and 0xFFFF) * 0.1
                val current = ((bb.getShort(4).toInt() and 0xFFFF) - 30000) * 0.1
                val soc = ((bb.getShort(6).toInt() and 0xFFFF) * 0.1).toInt()
                state.copy(totalVoltage = voltage, current = current, soc = soc)
            }
            0x92 -> {
                val maxT = (d[0].toInt() and 0xFF) - 40
                val minT = (d[2].toInt() and 0xFF) - 40
                state.copy(temps = listOf(minT.toDouble(), maxT.toDouble()))
            }
            0x93 -> {
                state.copy(
                    chargeFetOn = (d[1].toInt() and 0xFF) != 0,
                    dischargeFetOn = (d[2].toInt() and 0xFF) != 0
                )
            }
            0x94 -> {
                val cycles = bb.getShort(5).toInt() and 0xFFFF
                state.copy(cycles = cycles)
            }
            0x95 -> {
                val frameNo = d[0].toInt() and 0xFF
                val c1 = (bb.getShort(1).toInt() and 0xFFFF) * 0.001
                val c2 = (bb.getShort(3).toInt() and 0xFFFF) * 0.001
                val c3 = (bb.getShort(5).toInt() and 0xFFFF) * 0.001
                cellFrames[frameNo] = listOf(c1, c2, c3)
                val ordered = cellFrames.values.flatten().filter { it > 0.5 }
                state.copy(cells = ordered.map { CellReading(it) })
            }
            else -> state
        }
    }
}
