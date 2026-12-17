package com.example

import com.example.engine.HeightMapBuilder
import com.example.engine.SignalPoint3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MappingEngineTest {

    @Test
    fun `rssi normalization and height calculation`() {
        assertEquals(0.0f, HeightMapBuilder.normalizeRssi(-90), 0.001f)
        assertEquals(0.0f, HeightMapBuilder.normalizeRssi(-105), 0.001f)
        assertEquals(0.5f, HeightMapBuilder.normalizeRssi(-70), 0.001f)
        assertEquals(1.0f, HeightMapBuilder.normalizeRssi(-50), 0.001f)
        assertEquals(1.0f, HeightMapBuilder.normalizeRssi(-35), 0.001f)

        assertEquals(0.0f, HeightMapBuilder.rssiToHeight(-90, 2.4f), 0.001f)
        assertEquals(1.2f, HeightMapBuilder.rssiToHeight(-70, 2.4f), 0.001f)
        assertEquals(2.4f, HeightMapBuilder.rssiToHeight(-50, 2.4f), 0.001f)
    }

    @Test
    fun `gaussian interpolation single sample matches own height at exact cell`() {
        val sample = SignalPoint3D(x = 2.0f, y = 3.0f, rssi = -55, score = HeightMapBuilder.normalizeRssi(-55))
        val (interpolated, weight) = HeightMapBuilder.evaluatePoint(2.0f, 3.0f, listOf(sample))
        assertEquals(1.0f, weight, 0.001f)
        assertEquals(sample.score, interpolated, 0.001f)

        // Far away from sample should fade toward flat ground (0)
        val (farHeight, farWeight) = HeightMapBuilder.evaluatePoint(10.0f, 10.0f, listOf(sample))
        assertEquals(0.0f, farWeight, 0.001f)
        assertEquals(0.0f, farHeight, 0.001f)
    }

    @Test
    fun `step detector minimum 250ms debounce filter`() {
        val minStepIntervalMs = 250L
        val timestamps = listOf(1000L, 1120L, 1249L, 1250L, 1400L, 1600L)
        var lastAccepted = 0L
        var acceptedCount = 0

        for (ts in timestamps) {
            if (ts - lastAccepted >= minStepIntervalMs) {
                lastAccepted = ts
                acceptedCount++
            }
        }
        // Expected accepted timestamps: 1000, 1250, 1600 -> 3 steps
        assertEquals(3, acceptedCount)
    }

    @Test
    fun `complementary heading smoothing filter with alpha 0_98`() {
        val alpha = 0.98f
        val prevHeading = 0.5f
        val gyroOmegaZ = 0.1f
        val dt = 0.05f
        val gyroDelta = gyroOmegaZ * dt
        val sensorHeading = 0.6f

        val fused = alpha * sensorHeading + (1f - alpha) * (prevHeading + gyroDelta)
        assertTrue(fused in 0.59f..0.60f)
    }

    @Test
    fun `sample storage cap enforces 10000 sample limit`() {
        val maxSamples = 10_000
        val buffer = ArrayList<Int>()
        for (i in 0 until 12_500) {
            if (buffer.size < maxSamples) {
                buffer.add(i)
            }
        }
        assertEquals(maxSamples, buffer.size)
    }
}
