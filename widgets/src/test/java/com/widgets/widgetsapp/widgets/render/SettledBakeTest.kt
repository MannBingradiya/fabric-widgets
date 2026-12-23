package com.widgets.widgetsapp.widgets.render

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettledBakeTest {
    @Test
    fun settleIsLongerThanTheLauncherBurstGap() {
        // The realme launcher sent one size every ~220 ms during a drag or removal.
        assertTrue(SettledBake.SETTLE_MS > 220)
    }

    @Test
    fun cachedSizeBakesAtOnce() = runBlocking {
        val start = System.nanoTime()
        val result = SettledBake.run(cached = true, settleMs = 10_000) { "baked" }
        assertEquals("baked", result)
        assertTrue((System.nanoTime() - start) / 1_000_000 < 1_000)
    }

    @Test
    fun newSizeWaitsThenBakes() = runBlocking {
        val start = System.nanoTime()
        val result = SettledBake.run(cached = false, settleMs = 100) { 42 }
        assertEquals(42, result)
        assertTrue((System.nanoTime() - start) / 1_000_000 >= 100)
    }

    @Test
    fun burstOfSizesEndsInOneBake() = runBlocking {
        val bakes = AtomicInteger()
        // Each new size cancels the previous wait, as LaunchedEffect(spec) does on a new spec.
        var job = launch { SettledBake.run(false, 200) { bakes.incrementAndGet() } }
        repeat(5) {
            kotlinx.coroutines.delay(50)
            job.cancel()
            job = launch { SettledBake.run(false, 200) { bakes.incrementAndGet() } }
        }
        job.join()
        assertEquals(1, bakes.get())
    }

    @Test
    fun cancelledDuringTheWaitNeverBakes() = runBlocking {
        val bakes = AtomicInteger()
        val job = launch { SettledBake.run(false, 200) { bakes.incrementAndGet() } }
        kotlinx.coroutines.delay(50)
        job.cancel()
        job.join()
        assertEquals(0, bakes.get())
    }
}
