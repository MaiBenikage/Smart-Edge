package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins the persisted-session recovery of BlackScreenHelper. The overlay and
 * window paths are not covered here: they need a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BlackScreenHelperTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("black_screen_session", Context.MODE_PRIVATE)

    private fun helper() = BlackScreenHelper(
        context = context,
        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager,
        handler = Handler(Looper.getMainLooper()),
        enableDeviceAdmin = { false },
        closePanel = {},
        showIndicator = {},
        hideBars = {},
        showBars = {},
        isContentPickerActive = { false }
    )

    @Before fun clear() { prefs.edit().clear().commit() }

    @Test fun inactiveSessionIsLeftAlone() {
        prefs.edit().putInt("brightness", 77).commit()
        helper().restorePersisted()
        assertTrue(prefs.contains("brightness"))
    }

    @Test fun activeSessionIsClearedOnRestore() {
        prefs.edit()
            .putBoolean("active", true)
            .putInt("brightness", 77)
            .putFloat("brightness_float", 0.3f)
            .putInt("brightness_mode", 0)
            .putInt("screen_off_timeout", 30000)
            .putBoolean("true_screen_off", false)
            .commit()
        helper().restorePersisted()
        assertFalse(prefs.getBoolean("active", false))
        assertFalse(prefs.contains("brightness"))
    }

    @Test fun activeSessionWithTrueScreenOffIsClearedOnRestore() {
        prefs.edit()
            .putBoolean("active", true)
            .putInt("screen_off_timeout", 30000)
            .putBoolean("true_screen_off", true)
            .commit()
        helper().restorePersisted()
        assertFalse(prefs.getBoolean("active", false))
    }

    private fun dimmedSessionWithoutOverlay() {
        prefs.edit()
            .putBoolean("active", true)
            .putInt("brightness", 77)
            .putInt("brightness_mode", 0)
            .putInt("screen_off_timeout", 30000)
            .putBoolean("true_screen_off", false)
            .commit()
    }

    @Test fun deactivateClearsDimmedSessionWithoutOverlay() {
        dimmedSessionWithoutOverlay()
        helper().deactivate()
        assertFalse(prefs.getBoolean("active", false))
    }

    @Test fun disposeClearsDimmedSessionWithoutOverlay() {
        dimmedSessionWithoutOverlay()
        var pickerStopped = false
        helper().dispose { pickerStopped = true }
        assertTrue(pickerStopped)
        assertFalse(prefs.getBoolean("active", false))
    }

    @Test fun disposeWithNoSessionLeavesPrefsEmpty() {
        helper().dispose {}
        assertFalse(prefs.contains("active"))
    }

    @Test fun helperStartsInactive() {
        assertFalse(helper().isActive)
    }
}
