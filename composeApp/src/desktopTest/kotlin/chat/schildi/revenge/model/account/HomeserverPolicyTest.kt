package chat.schildi.revenge.model.account

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeserverPolicyTest {
    @Test
    fun playBuildOnlyAllowsHttps() {
        assertTrue(isHomeserverUrlAllowed("https://matrix.example.org", PLAY_STORE_APPLICATION_ID))
        assertFalse(isHomeserverUrlAllowed("http://matrix.example.org", PLAY_STORE_APPLICATION_ID))
    }

    @Test
    fun otherBuildsAllowLocalServers() {
        assertTrue(isHomeserverUrlAllowed("http://192.168.1.10:8008", "app.kite"))
    }
}
