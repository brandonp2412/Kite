package chat.schildi.revenge.compose.destination

import chat.schildi.revenge.compose.components.shouldShowTransientLoading
import kotlin.test.Test
import kotlin.test.assertEquals

class SplashScreenContentTest {
    @Test
    fun transientLoadingShowsOnlyAfterGracePeriodOrWhenForced() {
        // (gracePeriodElapsed, forceVisible) to expected visibility
        val cases = listOf(
            Triple(false, false, false), // short navigation must not flash the indicator
            Triple(true, false, true), // sustained loading shows after the grace period
            Triple(false, true, true), // a failed load can force it visible at once
        )
        cases.forEach { (gracePeriodElapsed, forceVisible, expected) ->
            assertEquals(
                expected,
                shouldShowTransientLoading(gracePeriodElapsed = gracePeriodElapsed, forceVisible = forceVisible),
                "gracePeriodElapsed=$gracePeriodElapsed forceVisible=$forceVisible",
            )
        }
    }
}
