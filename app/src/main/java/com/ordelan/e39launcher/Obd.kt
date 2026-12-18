package com.ordelan.e39launcher

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/** Read-only OBD-II over an ELM327 adapter. Only Mode 01 queries are ever sent; nothing writes to the car. */
class ObdLink(val input: InputStream, val output: OutputStream, val close: () -> Unit)

/** Payload bytes of a Mode 01 reply for [pid] (e.g. "0C"), or null for NO DATA / garbage. */
fun parsePid(response: String, pid: String): List<Int>? {
    val s = response.filter { it.isLetterOrDigit() }.uppercase()
    val i = s.indexOf("41$pid")
    if (i < 0) return null
    val hex = s.substring(i + 4).takeWhile { it in "0123456789ABCDEF" }
    return hex.chunked(2).filter { it.length == 2 }.map { it.toInt(16) }.takeIf { it.isNotEmpty() }
}

fun rpmOf(r: String): Int? = parsePid(r, "0C")?.takeIf { it.size >= 2 }?.let { (it[0] * 256 + it[1]) / 4 }
fun speedOf(r: String): Float? = parsePid(r, "0D")?.get(0)?.toFloat()
fun coolantOf(r: String): Float? = parsePid(r, "05")?.get(0)?.minus(40)?.toFloat()
fun fuelOf(r: String): Float? = parsePid(r, "2F")?.get(0)?.let { it * 100f / 255f }
fun oilTempOf(r: String): Float? = parsePid(r, "5C")?.get(0)?.minus(40)?.toFloat()
fun voltageOf(r: String): Float? = parsePid(r, "42")?.takeIf { it.size >= 2 }?.let { (it[0] * 256 + it[1]) / 1000f }

private const val REPLY_TIMEOUT_MS = 3_000L
// The first query makes the adapter search for the car's protocol; K-line cars (E39) can take 5-10 s.
private const val PROTOCOL_SEARCH_TIMEOUT_MS = 15_000L

class ObdAdapter(private val open: suspend () -> ObdLink) {
    private var link: ObdLink? = null

    suspend fun connect() {
        val l = open()
        try {
            listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0").forEach { send(l, it) }
            // Wait for the protocol search here, not inside the telemetry loop. No "41 00" reply means the ECU is off or asleep.
            if (parsePid(send(l, "0100", PROTOCOL_SEARCH_TIMEOUT_MS), "00") == null) throw IOException("No answer from the car")
            link = l
        } catch (e: Exception) {
            l.close()
            throw e
        }
    }

    suspend fun disconnect() {
        link?.close?.invoke()
        link = null
    }

    fun observeTelemetry(): Flow<VehicleTelemetry> = flow {
        val l = link ?: throw IOException("Not connected")
        var last = VehicleTelemetry()
        var n = 0
        while (true) {
            last = last.copy(rpm = rpmOf(send(l, "010C")), speedKmh = speedOf(send(l, "010D")))
            // Temperature and voltage change slowly; polling them every cycle only slows RPM down.
            if (n++ % 10 == 0) last = last.copy(
                coolantTemperature = coolantOf(send(l, "0105")), batteryVoltage = voltageOf(send(l, "0142")),
                // Older cars often answer NO DATA to these; that stays null and the UI shows `--`.
                fuelLevel = fuelOf(send(l, "012F")), oilTemperature = oilTempOf(send(l, "015C")),
            )
            emit(last)
        }
    }

    private suspend fun send(l: ObdLink, cmd: String, timeoutMs: Long = REPLY_TIMEOUT_MS): String = try {
        withTimeout(timeoutMs) {
            runInterruptible(Dispatchers.IO) {
                l.output.write("$cmd\r".toByteArray())
                l.output.flush()
                val sb = StringBuilder()
                while (true) {
                    val c = l.input.read()
                    if (c < 0) throw IOException("Adapter closed the connection")
                    if (c == '>'.code) break // ELM327 prompt: reply is complete
                    sb.append(c.toChar())
                }
                sb.toString()
            }
        }
    } catch (e: TimeoutCancellationException) {
        throw IOException("No reply to $cmd")
    }
}

private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

// ObdController handles SecurityException (permission missing) as NO_PERMISSION.
@SuppressLint("MissingPermission")
suspend fun bluetoothLink(context: Context, address: String): ObdLink = runInterruptible(Dispatchers.IO) {
    val bt = (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: throw IOException("No Bluetooth")
    val socket = bt.getRemoteDevice(address).createRfcommSocketToServiceRecord(SPP)
    try {
        socket.connect()
    } catch (e: IOException) {
        socket.close()
        throw e
    }
    ObdLink(socket.inputStream, socket.outputStream) { socket.close() }
}

/** Paired Bluetooth devices as (name, address); empty without permission. */
fun pairedDevices(context: Context): List<Pair<String, String>> = try {
    (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.bondedDevices.orEmpty()
        .map { (it.name ?: it.address) to it.address }
} catch (e: SecurityException) {
    emptyList()
}

enum class ObdStatus(val label: String) {
    NO_ADAPTER("No adapter selected"),
    CONNECTING("Connecting…"),
    CONNECTED("Connected"),
    RETRYING("Adapter not reachable, retrying"),
    NO_PERMISSION("Bluetooth permission needed"),
}

class ObdController(private val context: Context, private val scope: CoroutineScope) {
    var telemetry by mutableStateOf(VehicleTelemetry())
        private set
    var status by mutableStateOf(ObdStatus.NO_ADAPTER)
        private set
    private var job: Job? = null

    fun start(address: String?) {
        job?.cancel()
        telemetry = VehicleTelemetry()
        if (address == null) {
            status = ObdStatus.NO_ADAPTER
            return
        }
        job = scope.launch {
            while (true) {
                status = ObdStatus.CONNECTING
                val adapter = ObdAdapter { bluetoothLink(context, address) }
                try {
                    adapter.connect()
                    status = ObdStatus.CONNECTED
                    adapter.observeTelemetry().collect { telemetry = it }
                } catch (e: SecurityException) {
                    status = ObdStatus.NO_PERMISSION
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) { // IOException, or a bad stored address
                    status = ObdStatus.RETRYING
                } finally {
                    adapter.disconnect()
                    telemetry = VehicleTelemetry()
                }
                delay(3_000) // car off or dongle asleep: keep trying while the launcher is visible
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        telemetry = VehicleTelemetry()
    }
}
