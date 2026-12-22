package jp.kirin.ethereal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun isNewer_comparesSemanticVersionsNumerically() {
        assertTrue(UpdateChecker.isNewer("0.75.0", "0.76.0"))
        assertTrue(UpdateChecker.isNewer("0.9.9", "0.10.0"))
        assertTrue(UpdateChecker.isNewer("0.75.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("0.76.0", "0.76.0"))
        assertFalse(UpdateChecker.isNewer("0.76.0", "0.75.9"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "0.99.9"))
    }

    @Test
    fun isNewer_handlesPrefixAndSuffixSafely() {
        assertTrue(UpdateChecker.isNewer("v0.75.0", "V0.76.0-rc1"))
        assertTrue(UpdateChecker.isNewer("vv0.99.94", "VV0.99.95"))
        assertTrue(UpdateChecker.isNewer("0.75", "0.75.1"))
        assertFalse(UpdateChecker.isNewer("0.75.1", "0.75"))
    }

    @Test
    fun isNewer_handlesFourSegmentsAndBlankSafely() {
        assertTrue(UpdateChecker.isNewer("0.99.95", "0.99.95.1"))
        assertTrue(UpdateChecker.isNewer("0.99.95.1", "0.99.95.2"))
        assertFalse(UpdateChecker.isNewer("0.99.95.2", "0.99.95.1"))
        assertFalse(UpdateChecker.isNewer("0.99.95", ""))
        assertTrue(UpdateChecker.isNewer("", "0.0.1"))
    }
}