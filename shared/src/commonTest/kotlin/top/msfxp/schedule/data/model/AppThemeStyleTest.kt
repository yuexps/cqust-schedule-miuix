package top.msfxp.schedule.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class AppThemeStyleTest {
    @Test
    fun restoresSavedThemeStyle() {
        assertEquals(AppThemeStyle.MAGIC_OS, AppThemeStyle.fromString("magic_os"))
        assertEquals(AppThemeStyle.HYPER_OS, AppThemeStyle.fromString("hyper_os"))
    }

    @Test
    fun fallsBackToHyperOsForMissingOrUnknownValue() {
        assertEquals(AppThemeStyle.HYPER_OS, AppThemeStyle.fromString(null))
        assertEquals(AppThemeStyle.HYPER_OS, AppThemeStyle.fromString(""))
        assertEquals(AppThemeStyle.HYPER_OS, AppThemeStyle.fromString("unknown"))
    }
}
