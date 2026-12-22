package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetPreviewTest {
    @Test
    fun fitPreviewSize_preservesWideAspectRatio() {
        assertEquals(200 to 100, fitPreviewSize(400, 200, 200, 200))
    }

    @Test
    fun fitPreviewSize_preservesTallAspectRatio() {
        assertEquals(50 to 100, fitPreviewSize(100, 200, 200, 100))
    }

    @Test
    fun fitPreviewSize_handlesUnknownIntrinsicSize() {
        assertEquals(210 to 135, fitPreviewSize(-1, -1, 210, 135))
        assertEquals(210 to 135, fitPreviewSize(0, 100, 210, 135))
    }
}
