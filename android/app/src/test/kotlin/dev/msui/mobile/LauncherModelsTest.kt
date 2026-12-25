package dev.msui.mobile

import dev.msui.mobile.core.GestureAction
import dev.msui.mobile.core.LauncherConfig
import dev.msui.mobile.core.ThemeMode
import dev.msui.mobile.system.DetectedGesture
import dev.msui.mobile.system.GestureEngine
import dev.msui.mobile.wellbeing.WellbeingController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherModelsTest {

    @Test
    fun gestureEngineClassifiesDominantAxisAndRejectsAmbiguousDiagonals() {
        assertEquals(DetectedGesture.SWIPE_UP, GestureEngine.classifyDrag(10f, -200f))
        assertEquals(DetectedGesture.SWIPE_DOWN, GestureEngine.classifyDrag(5f, 180f))
        assertEquals(DetectedGesture.SWIPE_LEFT, GestureEngine.classifyDrag(-190f, 12f))
        assertEquals(DetectedGesture.SWIPE_RIGHT, GestureEngine.classifyDrag(220f, -8f))
        assertNull(GestureEngine.classifyDrag(40f, -40f))
        assertNull(GestureEngine.classifyDrag(160f, -150f))
    }

    @Test
    fun defaultConfigMatchesMinimalAmoledSpec() {
        val cfg = LauncherConfig()
        assertEquals(ThemeMode.AMOLED, cfg.theme.mode)
        assertEquals("#000000", cfg.theme.background)
        assertEquals("#FFFFFF", cfg.theme.text)
        assertEquals("#A78BFA", cfg.theme.accent)
        assertEquals(false, cfg.apps.showIcons)
        assertEquals(false, cfg.focus.enabled)
        assertEquals(GestureAction.OPEN_DRAWER, cfg.gestures.swipeUp)
    }

    @Test
    fun durationFormattingIsCompact() {
        assertEquals("45m", WellbeingController.formatDurationMinutes(45))
        assertEquals("2h", WellbeingController.formatDurationMinutes(120))
        assertEquals("1h 15m", WellbeingController.formatDurationMinutes(75))
    }
}
