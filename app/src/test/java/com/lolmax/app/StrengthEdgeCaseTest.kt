package com.lolmax.app

import com.lolmax.app.data.repository.StatsRepository
import com.lolmax.app.domain.Gender
import com.lolmax.app.domain.LevelThresholds
import com.lolmax.app.domain.OneRepMax
import com.lolmax.app.domain.SetEntry
import com.lolmax.app.domain.StandardsEngine
import com.lolmax.app.domain.Wilks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Edge cases for the pure domain logic (no Android/Room dependencies).
 * Complements [DomainTest] with boundary, clamp and malformed-input coverage.
 */
class StrengthEdgeCaseTest {

    private val thresholds = LevelThresholds(50.0, 75.0, 100.0, 125.0, 150.0)

    // -- OneRepMax ---------------------------------------------------------

    @Test
    fun `estimate clamps reps at or below one`() {
        assertEquals(100.0, OneRepMax.estimate(100.0, 1), 1e-9)
        assertEquals(100.0, OneRepMax.estimate(100.0, 0), 1e-9)
        assertEquals(100.0, OneRepMax.estimate(100.0, -3), 1e-9)
    }

    @Test
    fun `epley matches formula for higher reps`() {
        assertEquals(120.0 * (1 + 8.0 / 30), OneRepMax.estimate(120.0, 8), 1e-9)
    }

    @Test
    fun `percent table known values`() {
        assertEquals(100.0, OneRepMax.percentOf1rm(1), 1e-9)
        assertEquals(89.0, OneRepMax.percentOf1rm(5), 1e-9)
        assertEquals(75.0, OneRepMax.percentOf1rm(10), 1e-9)
        assertEquals(60.0, OneRepMax.percentOf1rm(20), 1e-9)
    }

    @Test
    fun `percent table clamps outside supported rep range`() {
        assertEquals(50.0, OneRepMax.percentOf1rm(0), 1e-9)
        assertEquals(50.0, OneRepMax.percentOf1rm(31), 1e-9)
        assertEquals(50.0, OneRepMax.percentOf1rm(100), 1e-9)
    }

    @Test
    fun `weightForPercent scales linearly`() {
        assertEquals(80.0, OneRepMax.weightForPercent(100.0, 80.0), 1e-9)
        assertEquals(112.5, OneRepMax.weightForPercent(150.0, 75.0), 1e-9)
    }

    // -- StandardsEngine ---------------------------------------------------

    @Test
    fun `percentile guards non-finite and non-positive input`() {
        assertEquals(0.0, StandardsEngine.percentileFor(0.0, thresholds), 1e-9)
        assertEquals(0.0, StandardsEngine.percentileFor(-10.0, thresholds), 1e-9)
        assertEquals(0.0, StandardsEngine.percentileFor(Double.NaN, thresholds), 1e-9)
        assertEquals(0.0, StandardsEngine.percentileFor(Double.POSITIVE_INFINITY, thresholds), 1e-9)
    }

    @Test
    fun `percentile saturates at 100 above elite`() {
        assertEquals(100.0, StandardsEngine.percentileFor(100_000.0, thresholds), 1e-9)
    }

    // -- Wilks -------------------------------------------------------------

    @Test
    fun `wilks clamps bodyweight to the supported range`() {
        val atFloor = Wilks.score(35.0, 300.0, Gender.MALE)
        assertEquals(atFloor, Wilks.score(1.0, 300.0, Gender.MALE), 1e-9)
        val atCeiling = Wilks.score(170.0, 300.0, Gender.MALE)
        assertEquals(atCeiling, Wilks.score(400.0, 300.0, Gender.MALE), 1e-9)
    }

    // -- StatsRepository.aggregate ----------------------------------------

    @Test
    fun `aggregate counts null-weight bodyweight sets`() {
        val stats = StatsRepository.aggregate(
            listOf(
                SetEntry(null, 12, false),
                SetEntry(null, 15, false),
            )
        )
        assertEquals(2, stats.workingSetCount)
        assertEquals(27, stats.totalReps)
        assertEquals(15, stats.bestReps)
        assertNull(stats.bestWeightKg)
        assertEquals(0.0, stats.bestOneRmKg, 1e-9)
    }

    @Test
    fun `aggregate ignores warm-up sets`() {
        val stats = StatsRepository.aggregate(
            listOf(
                SetEntry(200.0, 5, isWarmup = true),
                SetEntry(100.0, 5, isWarmup = false),
            )
        )
        assertEquals(1, stats.workingSetCount)
        assertEquals(100.0, stats.bestWeightKg!!, 1e-9)
        assertEquals(500.0, stats.totalVolumeKg, 1e-9)
    }
}
