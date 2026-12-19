package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrawerButtonPosTest {

    @Test
    fun roundTripPreservesNormalizedCoordinates() {
        val raw = SettingsStore.serializeNormalizedPos(0.25f, 0.75f)
        assertEquals("0.2500,0.7500", raw)
        val pos = SettingsStore.parseNormalizedPos(raw)
        assertEquals(0.25f, pos!!.first, 1e-4f)
        assertEquals(0.75f, pos.second, 1e-4f)
    }

    @Test
    fun roundTripHandlesBoundaryValues() {
        assertEquals("0.0000,0.0000", SettingsStore.serializeNormalizedPos(0f, 0f))
        assertEquals("1.0000,1.0000", SettingsStore.serializeNormalizedPos(1f, 1f))
        val pos = SettingsStore.parseNormalizedPos("0.0000,1.0000")
        assertEquals(0f, pos!!.first, 1e-4f)
        assertEquals(1f, pos.second, 1e-4f)
    }

    @Test
    fun serializeClampsOutOfRangeValues() {
        assertEquals("1.0000,0.0000", SettingsStore.serializeNormalizedPos(1.5f, -0.5f))
        assertEquals("0.0000,1.0000", SettingsStore.serializeNormalizedPos(-2f, 3f))
    }

    @Test
    fun parseClampsOutOfRangeValues() {
        val pos = SettingsStore.parseNormalizedPos("2.0,0.5")
        assertEquals(1f, pos!!.first, 1e-4f)
        assertEquals(0.5f, pos.second, 1e-4f)
        val neg = SettingsStore.parseNormalizedPos("-1.0,0.25")
        assertEquals(0f, neg!!.first, 1e-4f)
        assertEquals(0.25f, neg.second, 1e-4f)
    }

    @Test
    fun parseTrimsWhitespace() {
        val pos = SettingsStore.parseNormalizedPos(" 0.5 , 0.25 ")
        assertEquals(0.5f, pos!!.first, 1e-4f)
        assertEquals(0.25f, pos.second, 1e-4f)
    }

    @Test
    fun parseReturnsNullForBlankInput() {
        assertNull(SettingsStore.parseNormalizedPos(""))
        assertNull(SettingsStore.parseNormalizedPos("   "))
    }

    @Test
    fun parseReturnsNullForMalformedInput() {
        assertNull(SettingsStore.parseNormalizedPos("1"))
        assertNull(SettingsStore.parseNormalizedPos("1,2,3"))
        assertNull(SettingsStore.parseNormalizedPos("a,b"))
        assertNull(SettingsStore.parseNormalizedPos("0.5,"))
        assertNull(SettingsStore.parseNormalizedPos(",0.5"))
    }

    @Test
    fun parseReturnsNullForNonFiniteInput() {
        assertNull(SettingsStore.parseNormalizedPos("NaN,0.5"))
        assertNull(SettingsStore.parseNormalizedPos("0.5,NaN"))
        assertNull(SettingsStore.parseNormalizedPos("Infinity,0.5"))
        assertNull(SettingsStore.parseNormalizedPos("0.5,-Infinity"))
    }
}