package jp.kirin.ethereal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAdminTest {

    @Test
    fun isSuccessOutput_allowsPackageNamesContainingError() {
        assertTrue(AppAdmin.isSuccessOutput(0, "Package com.example.errorhelper new state: enabled\n"))
        assertTrue(AppAdmin.isSuccessOutput(0, "Success\n"))
    }

    @Test
    fun isSuccessOutput_rejectsRealPmAndSuErrors() {
        assertFalse(AppAdmin.isSuccessOutput(1, "Success"))
        assertFalse(AppAdmin.isSuccessOutput(0, "Failure [DELETE_FAILED_INTERNAL_ERROR]"))
        assertFalse(AppAdmin.isSuccessOutput(0, "Error: Unknown package"))
        assertFalse(AppAdmin.isSuccessOutput(0, "java.lang.SecurityException: Permission denied"))
    }
}
