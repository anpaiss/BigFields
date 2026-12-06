package com.anpaiss.bigfields

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SilentStreamTest {

    @Test fun `a stream that never sends is null after the wait`() = runBlocking {
        val silent = flow<Double?> { awaitCancellation() }
        assertNull(silent.orNullAfter(50).first())
    }

    @Test fun `a stream that sends at once has no null before its value`() = runBlocking {
        assertEquals(listOf<Double?>(5.0), flowOf<Double?>(5.0).orNullAfter(50).take(1).toList())
    }

    @Test fun `zone 0 is no zone, zones above 5 stay`() {
        assertNull(ZoneSource.HR.zoneOf(0.0))
        assertEquals(6, ZoneSource.POWER.zoneOf(6.0))
        assertEquals(3, ZoneSource.ICE_NOW.zoneOf(0.0))
        assertNull(ZoneSource.ICE_NEXT.zoneOf(-1.0))
    }
}
