package io.paritytech.polkadotapp.app.root.navigation.chats

import androidx.core.os.BundleCompat
import androidx.navigation.NavController
import io.paritytech.polkadotapp.app.R
import io.paritytech.polkadotapp.app.root.navigation.BaseNavigator
import io.paritytech.polkadotapp.app.root.navigation.NavigationHolder
import io.paritytech.polkadotapp.app.root.presentation.root.ScanPanelRequests
import io.paritytech.polkadotapp.common.utils.toPayloadBundle
import io.paritytech.polkadotapp.feature_chats_api.domain.model.computeChatId
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatFeedPayload
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.toOpenChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.ChatsRouter
import io.paritytech.polkadotapp.feature_chats_impl.presentation.shareToChat.ShareToChatPayload
import io.paritytech.polkadotapp.feature_wallet_api.presentation.enterAmount.SendEnterAmountPayload
import javax.inject.Inject

class ChatsNavigator @Inject constructor(
    private val navigationHolder: NavigationHolder,
    private val scanPanelRequests: ScanPanelRequests,
) : BaseNavigator(navigationHolder), ChatsRouter {
    override fun openChatFeed(payload: ChatFeedPayload) {
        performNavigation(
            actionId = R.id.action_global_to_chatFeedFragment,
            args = payload.toPayloadBundle()
        )
    }

    internal fun openInviteChatFeed(payload: ChatFeedPayload): Boolean {
        val controller = navigationHolder.navController ?: return false
        if (!controller.hasMainGraph()) return false
        val current = controller.currentBackStackEntry ?: return false
        if (current.destination.id == R.id.chatFeedFragment) {
            val currentPayload = current.arguments?.let {
                BundleCompat.getParcelable(it, ChatFeedPayload::class.java.name, ChatFeedPayload::class.java)
            }
            if (currentPayload?.toOpenChatRequest()?.computeChatId() == payload.toOpenChatRequest().computeChatId()) return true
        }
        val action = R.id.action_global_to_chatFeedFragment
        if (current.destination.getAction(action) == null) return false
        controller.navigate(action, payload.toPayloadBundle())
        return controller.currentBackStackEntry !== current && controller.currentDestination?.id == R.id.chatFeedFragment
    }

    override fun openChatSearch() {
        performNavigation(R.id.action_global_to_chatSearchFragment)
    }

    override fun openAddContact() {
        scanPanelRequests.requestOpen()
    }

    override fun openEnterAmount(payload: SendEnterAmountPayload) {
        performNavigation(
            actionId = R.id.action_global_to_send_enter_amount_graph,
            args = payload.toPayloadBundle()
        )
    }

    override fun openMessageRequests() {
        performNavigation(R.id.action_global_to_chatRequestsListFragment)
    }

    override fun openShareToChat(payload: ShareToChatPayload) {
        performNavigation(
            actionId = R.id.action_global_to_shareToChatFragment,
            args = payload.toPayloadBundle()
        )
    }
}

internal fun NavController.hasMainGraph(): Boolean = try {
    getBackStackEntry(R.id.main_graph)
    true
} catch (_: IllegalArgumentException) {
    false
}
