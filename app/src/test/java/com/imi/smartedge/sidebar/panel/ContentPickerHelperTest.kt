package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins the start guard and the stop cleanup of ContentPickerHelper. Border
 * drawing, tap-to-copy and the clipboard flush need a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContentPickerHelperTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var closed = 0

    private fun helper(blackScreen: Boolean = false) = ContentPickerHelper(
        context = context,
        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager,
        handler = Handler(Looper.getMainLooper()),
        closePanelImmediate = { closed++ },
        showIndicator = {},
        isBlackScreenActive = { blackScreen }
    )

    @Test fun startIsRefusedWhileBlackScreenIsActive() {
        val h = helper(blackScreen = true)
        h.start()
        assertFalse(h.isActive)
        assertEquals(0, closed)
    }

    @Test fun stopWhenInactiveIsANoOp() {
        val h = helper()
        h.stop()
        assertFalse(h.isActive)
    }

    @Test fun startThenStopClearsStateAndCallback() {
        val h = helper()
        h.start()
        assertTrue(h.isActive)
        assertEquals(1, closed)
        h.stop()
        assertFalse(h.isActive)
        assertNull(PanelAccessibilityService.contentPickerCallback)
    }
}
