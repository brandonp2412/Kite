package chat.schildi.revenge.compose.destination.conversation.userlist

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import chat.schildi.revenge.Destination
import chat.schildi.revenge.LocalDestinationState
import chat.schildi.revenge.NavigationPreference
import chat.schildi.revenge.actions.LocalKeyboardActionHandler
import chat.schildi.revenge.compose.components.TopNavigation
import chat.schildi.revenge.compose.components.TopNavigationIcon
import chat.schildi.revenge.compose.components.TopNavigationSearchOrTitle
import chat.schildi.revenge.compose.components.TopNavigationTitle
import chat.schildi.revenge.compose.search.LocalSearchProvider
import chat.schildi.revenge.platformWindowManager
import org.jetbrains.compose.resources.stringResource
import shire.res.generated.resources.Res
import shire.res.generated.resources.action_close

internal fun shouldNavigateToInboxFromConversationDetails(appOwnsWindows: Boolean) = !appOwnsWindows

@Composable
fun ConversationDetailsTopNavigation(
    title: String,
    additionalIcons: @Composable () -> Unit = {},
) {
    val destinationState = LocalDestinationState.current
    val keyHandler = LocalKeyboardActionHandler.current
    TopNavigation {
        TopNavigationIcon(
            Icons.AutoMirrored.Default.ArrowBack,
            stringResource(Res.string.action_close),
        ) {
            if (shouldNavigateToInboxFromConversationDetails(platformWindowManager.appOwnsWindows)) {
                destinationState?.navigate(Destination.Inbox, NavigationPreference.REPLACE)
            } else {
                destinationState?.closeScreen(keyHandler)
            }
        }
        val searchProvider = LocalSearchProvider.current
        if (searchProvider != null) {
            TopNavigationSearchOrTitle(title, searchProvider = searchProvider)
        } else {
            TopNavigationTitle(title)
        }
        additionalIcons()
    }
}
