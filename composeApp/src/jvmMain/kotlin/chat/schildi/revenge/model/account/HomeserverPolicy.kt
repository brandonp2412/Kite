package chat.schildi.revenge.model.account

internal const val PLAY_STORE_APPLICATION_ID = "com.presley.kite"

/** Only the Google Play build insists on HTTPS, so other builds keep working with local servers. */
internal fun isHomeserverUrlAllowed(url: String, applicationId: String): Boolean =
    applicationId != PLAY_STORE_APPLICATION_ID || url.startsWith("https://", ignoreCase = true)
