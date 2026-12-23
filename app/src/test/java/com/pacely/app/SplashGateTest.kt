package com.pacely.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashGateTest {
    private val deadline = 1_000L

    @Test fun waitsWhileSettingsLoad() {
        assertTrue(keepSplashOnScreen(onboardingDone = null, contentReady = false, nowMs = 0, deadlineMs = deadline))
    }

    @Test fun onboardingShowsStraightAway() {
        assertFalse(keepSplashOnScreen(onboardingDone = false, contentReady = false, nowMs = 0, deadlineMs = deadline))
    }

    @Test fun waitsForHomeData() {
        assertTrue(keepSplashOnScreen(onboardingDone = true, contentReady = false, nowMs = 500, deadlineMs = deadline))
    }

    @Test fun goesOnceHomeHasData() {
        assertFalse(keepSplashOnScreen(onboardingDone = true, contentReady = true, nowMs = 500, deadlineMs = deadline))
    }

    @Test fun neverWaitsPastTheLimit() {
        assertFalse(keepSplashOnScreen(onboardingDone = true, contentReady = false, nowMs = deadline, deadlineMs = deadline))
        assertFalse(keepSplashOnScreen(onboardingDone = true, contentReady = false, nowMs = deadline + 5_000, deadlineMs = deadline))
    }
}
