package com.imi.smartedge.sidebar.panel

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins the hide/restore bookkeeping and the route choice. The capture itself,
 * device admin, accessibility, Shizuku and root need a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ToolActionsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(Job())
    private val view = View(context).apply { alpha = 0.5f }
    private var indicatorHidden = 0

    private fun actions() = ToolActions(
        context = context,
        handler = Handler(Looper.getMainLooper()),
        scope = scope,
        viewsToHide = { listOf(view) },
        hideIndicatorNow = { indicatorHidden++ },
        closePanelImmediate = {},
        showIndicator = {},
        isAccessibilityEnabled = { false },
        isBlackScreenActive = { false },
        isContentPickerActive = { false }
    )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun routeFollowsAccessibility() {
        assertEquals(AutomationRoute.ACCESSIBILITY, routeFor(true))
        assertEquals(AutomationRoute.AUTOMATION, routeFor(false))
    }

    @Test
    fun restoredAlphaFallsBackToOpaque() {
        assertEquals(0.4f, restoredAlpha(listOf(0.4f), 0), 0f)
        assertEquals(1f, restoredAlpha(listOf(0.4f), 3), 0f)
        assertEquals(1f, restoredAlpha(null, 0), 0f)
    }

    @Test
    fun screenshotHidesThenRestoresOriginalAlpha() {
        val t = actions()
        t.screenshot()
        assertEquals(0f, view.alpha, 0f)
        assertTrue(t.isScreenshotHideActive)
        t.restoreScreenshotUi()
        assertEquals(0.5f, view.alpha, 0f)
        assertFalse(t.isScreenshotHideActive)
    }

    @Test
    fun twoRapidScreenshotsKeepTheOriginalAlpha() {
        val t = actions()
        t.screenshot()
        t.screenshot()
        assertEquals(2, indicatorHidden)
        t.restoreScreenshotUi()
        assertEquals(0.5f, view.alpha, 0f)
    }

    @Test
    fun disposeClearsTheHideState() {
        val t = actions()
        t.screenshot()
        t.dispose()
        assertFalse(t.isScreenshotHideActive)
    }
}
