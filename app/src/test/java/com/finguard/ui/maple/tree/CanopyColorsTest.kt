package com.finguard.ui.maple.tree

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CanopyColorsTest {

    private val springGreenBright = Color(0xFF4DC76A)
    private val springGreenWarm = Color(0xFF38A855)
    private val autumnThin = Color(0xFF8B7355)
    private val autumnCool = Color(0xFF6B6055)

    @Test
    fun health_1_0_returns_spring_green() {
        val (leaf, leafDeep) = canopyColorsForHealth(1f)
        assertEquals(springGreenBright, leaf)
        assertEquals(springGreenWarm, leafDeep)
    }

    @Test
    fun health_0_8_returns_spring_green() {
        val (leaf, _) = canopyColorsForHealth(0.8f)
        assertEquals(springGreenBright, leaf)
    }

    @Test
    fun health_0_0_returns_autumn_palette() {
        val (leaf, leafDeep) = canopyColorsForHealth(0f)
        assertEquals(autumnThin, leaf)
        assertEquals(autumnCool, leafDeep)
    }

    @Test
    fun health_0_2_returns_autumn_palette() {
        val (leaf, leafDeep) = canopyColorsForHealth(0.2f)
        assertEquals(autumnThin, leaf)
        assertEquals(autumnCool, leafDeep)
    }

    @Test
    fun thriving_and_tight_produce_different_colors() {
        val (leafHigh, _) = canopyColorsForHealth(1f)
        val (leafLow, _) = canopyColorsForHealth(0f)
        assertNotEquals(leafHigh, leafLow)
    }

    @Test
    fun health_clamps_above_one() {
        val atOne = canopyColorsForHealth(1f)
        val aboveOne = canopyColorsForHealth(2f)
        assertEquals(atOne, aboveOne)
    }

    @Test
    fun health_clamps_below_zero() {
        val atZero = canopyColorsForHealth(0f)
        val belowZero = canopyColorsForHealth(-1f)
        assertEquals(atZero, belowZero)
    }

    @Test
    fun health_0_5_returns_warm_green() {
        val (leaf, _) = canopyColorsForHealth(0.5f)
        assertEquals(springGreenWarm, leaf)
    }
}
