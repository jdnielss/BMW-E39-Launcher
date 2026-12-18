package com.ordelan.e39launcher

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.InputStream
import java.io.OutputStream

/** Answers each CR-terminated command synchronously, like an ELM327 with echo and spaces off. */
private class FakeElm(private val replies: Map<String, String>, private val slow: Map<String, Long> = emptyMap()) {
    private val pending = ArrayDeque<Int>()
    private val cmd = StringBuilder()
    val sent = mutableListOf<String>()
    private val output = object : OutputStream() {
        override fun write(b: Int) {
            if (b == '\r'.code) {
                sent += cmd.toString()
                slow[cmd.toString()]?.let { Thread.sleep(it) }
                (replies[cmd.toString()] ?: "OK").plus("\r\r>").forEach { pending.addLast(it.code) }
                cmd.clear()
            } else cmd.append(b.toChar())
        }
    }
    private val input = object : InputStream() {
        override fun read(): Int = if (pending.isEmpty()) -1 else pending.removeFirst()
    }
    fun link() = ObdLink(input, output) {}
}

class ObdTest {
    @Test
    fun parsesRepliesWithNoiseAndSpaces() {
        assertEquals(1726, rpmOf("SEARCHING...\r41 0C 1A F8 \r"))
        assertEquals(50f, speedOf("410D32")!!, 0f)
        assertEquals(83f, coolantOf("41057B")!!, 0f)
        assertEquals(14.4f, voltageOf("41423840")!!, 0.001f)
    }

    @Test
    fun noDataAndGarbageAreNull() {
        assertNull(rpmOf("NO DATA"))
        assertNull(rpmOf("?"))
        assertNull(rpmOf("UNABLE TO CONNECT"))
        assertNull(rpmOf("410C1A")) // truncated: RPM needs two bytes
    }

    @Test
    fun adapterReadsTelemetryAndOnlySendsReadQueries() = runBlocking {
        val elm = FakeElm(mapOf("0100" to "4100BE3FA813", "010C" to "SEARCHING...\r410C1AF8", "010D" to "410D32", "0105" to "41057B", "0142" to "41423840"))
        val adapter = ObdAdapter { elm.link() }
        adapter.connect()
        val t = adapter.observeTelemetry().first()
        adapter.disconnect()
        assertEquals(VehicleTelemetry(50f, 1726, 83f, 14.4f), t)
        // Only AT setup and Mode 01 reads; never any other mode (control/write/clear codes).
        assertEquals(true, elm.sent.all { it.startsWith("AT") || it.startsWith("01") })
    }

    @Test
    fun connectWaitsOutASlowProtocolSearchButNormalRepliesStillTimeOutAt3s() = runBlocking {
        val slowSearch = FakeElm(mapOf("0100" to "SEARCHING...\r4100BE3FA813"), slow = mapOf("0100" to 3_500L))
        ObdAdapter { slowSearch.link() }.connect() // 3.5 s > the 3 s reply timeout: must not throw
        val slowAt = FakeElm(emptyMap(), slow = mapOf("ATZ" to 3_500L))
        assertEquals(true, runCatching { ObdAdapter { slowAt.link() }.connect() }.isFailure)
    }

    @Test
    fun connectFailsWhenTheCarDoesNotAnswerTheFirstQuery() = runBlocking {
        val asleep = FakeElm(mapOf("0100" to "UNABLE TO CONNECT"))
        assertEquals(true, runCatching { ObdAdapter { asleep.link() }.connect() }.isFailure)
    }

    @Test
    fun parsesFuelAndOilAndIgnoresNoData() {
        assertEquals(50f, fuelOf("412F80")!!, 0.5f)
        assertEquals(90f, oilTempOf("415C82")!!, 0f)
        assertEquals(null, fuelOf("NO DATA"))
        assertEquals(null, oilTempOf("OK"))
    }

    @Test
    fun gaugeFractionClampsAndTreatsNullAsEmpty() {
        assertEquals(0f, gaugeFraction(null, 8f), 0f)
        assertEquals(1f, gaugeFraction(99f, 8f), 0f)
        assertEquals(0.5f, gaugeFraction(4f, 8f), 0f)
    }
}
