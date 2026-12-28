package com.edureminder.quicktube.core.data

import com.edureminder.quicktube.core.model.EqualizerSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class EqualizerSettingsTest {
    @Test
    fun encodesAndDecodesRoundTrip() {
        val original = EqualizerSettings(enabled = true, presetIndex = 2, bandLevels = listOf(-300, 0, 150, 400, 250), bassStrength = 650)
        assertEquals(original, EqualizerSettings.decode(original.encode()))
    }

    @Test
    fun decodesDefaultsAndClampsBassStrength() {
        assertEquals(EqualizerSettings(), EqualizerSettings.decode(null))
        assertEquals(EqualizerSettings(), EqualizerSettings.decode("bad|data"))
        assertEquals(1000, EqualizerSettings.decode("true|-1|0,0|5000").bassStrength)
        assertEquals(0, EqualizerSettings.decode("true|-1|0,0|-50").bassStrength)
    }
}
