package top.msfxp.schedule.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class AppThemeStyleTest {
    @Test
    fun restoresSavedThemeStyle() {
        assertEquals(AppThemeStyle.MORNING_BLUE, AppThemeStyle.fromString("morning_blue"))
        assertEquals(AppThemeStyle.DUSK_VIOLET, AppThemeStyle.fromString("dusk_violet"))
    }

    @Test
    fun fallsBackToMagicOsForMissingOrUnknownValue() {
        assertEquals(AppThemeStyle.MORNING_BLUE, AppThemeStyle.fromString(null))
        assertEquals(AppThemeStyle.MORNING_BLUE, AppThemeStyle.fromString(""))
        assertEquals(AppThemeStyle.MORNING_BLUE, AppThemeStyle.fromString("unknown"))
    }
}
