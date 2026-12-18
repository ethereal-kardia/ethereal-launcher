package jp.kirin.ethereal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutStoreTest {

    @Test
    fun isOrientationKey_neverConfusesPortraitWithLandscape() {
        val portraitKey = "p_app:com.example/.Main"
        val landscapeKey = "p_L_app:com.example/.Main"

        assertTrue(HomeLayoutStore.isOrientationKey(portraitKey, landscape = false))
        assertFalse(HomeLayoutStore.isOrientationKey(landscapeKey, landscape = false))

        assertTrue(HomeLayoutStore.isOrientationKey(landscapeKey, landscape = true))
        assertFalse(HomeLayoutStore.isOrientationKey(portraitKey, landscape = true))
    }
}