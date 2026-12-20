package jp.kirin.ethereal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionCheckerTest {

    @Test
    fun isMiuiEnvironment_detectsXiaomiBrandsAndProps() {
        assertTrue(PermissionChecker.isMiuiEnvironment("Xiaomi", "Xiaomi", "", ""))
        assertTrue(PermissionChecker.isMiuiEnvironment("Xiaomi", "Redmi", "", ""))
        assertTrue(PermissionChecker.isMiuiEnvironment("unknown", "POCO", "", ""))
        assertTrue(PermissionChecker.isMiuiEnvironment("other", "other", "V14", ""))
        assertTrue(PermissionChecker.isMiuiEnvironment("other", "other", "", "OS1.0"))
        assertFalse(PermissionChecker.isMiuiEnvironment("Headwolf", "Fpad5", "", ""))
        assertFalse(PermissionChecker.isMiuiEnvironment("Google", "google", "", ""))
    }

    @Test
    fun filterUndismissed_excludesDismissedPermissions() {
        val all = listOf(MissingPermission.DEFAULT_HOME, MissingPermission.MIUI_BG_START)
        assertEquals(all, PermissionChecker.filterUndismissed(all, emptySet()))
        assertEquals(
            listOf(MissingPermission.MIUI_BG_START),
            PermissionChecker.filterUndismissed(all, setOf(MissingPermission.DEFAULT_HOME.id))
        )
        assertEquals(
            emptyList<MissingPermission>(),
            PermissionChecker.filterUndismissed(
                all,
                setOf(MissingPermission.DEFAULT_HOME.id, MissingPermission.MIUI_BG_START.id)
            )
        )
    }
}