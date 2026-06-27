package com.finguard.ui.maple.tree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LeafPileCountTest {

    @Test
    fun zero_spend_produces_zero_pile() {
        assertEquals(0, leafPileCount(0f, MapleMode.DAILY))
        assertEquals(0, leafPileCount(0f, MapleMode.MONTHLY))
    }

    @Test
    fun full_spend_daily_is_60_percent_of_max() {
        val result = leafPileCount(1f, MapleMode.DAILY)
        assertEquals((MAX_PILE * 0.6f).toInt(), result)
    }

    @Test
    fun full_spend_monthly_is_full_max() {
        val result = leafPileCount(1f, MapleMode.MONTHLY)
        assertEquals(MAX_PILE, result)
    }

    @Test
    fun daily_pile_is_always_smaller_than_monthly_at_same_fraction() {
        val daily = leafPileCount(0.8f, MapleMode.DAILY)
        val monthly = leafPileCount(0.8f, MapleMode.MONTHLY)
        assertTrue(daily < monthly)
    }

    @Test
    fun spend_fraction_is_clamped_above_one() {
        val atOne = leafPileCount(1f, MapleMode.MONTHLY)
        val aboveOne = leafPileCount(1.5f, MapleMode.MONTHLY)
        assertEquals(atOne, aboveOne)
    }

    @Test
    fun spend_fraction_negative_produces_zero() {
        assertEquals(0, leafPileCount(-0.5f, MapleMode.DAILY))
        assertEquals(0, leafPileCount(-0.5f, MapleMode.MONTHLY))
    }

    @Test
    fun half_spend_daily_is_30_percent_of_max() {
        val result = leafPileCount(0.5f, MapleMode.DAILY)
        assertEquals((MAX_PILE * 0.5f * 0.6f).toInt(), result)
    }

    @Test
    fun half_spend_monthly_is_50_percent_of_max() {
        val result = leafPileCount(0.5f, MapleMode.MONTHLY)
        assertEquals((MAX_PILE * 0.5f).toInt(), result)
    }
}
