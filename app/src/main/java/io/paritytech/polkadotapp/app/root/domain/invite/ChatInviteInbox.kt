package io.paritytech.polkadotapp.app.root.domain.invite

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatFeedPayload
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal sealed interface ChatInviteDestination {
    data class Chat(val payload: ChatFeedPayload) : ChatInviteDestination
    data object Unavailable : ChatInviteDestination
    data object TryAgain : ChatInviteDestination
}

internal sealed interface ChatInviteReplay {
    data object Skipped : ChatInviteReplay
    data object Unavailable : ChatInviteReplay
    data object TryAgain : ChatInviteReplay
    data object Opened : ChatInviteReplay
}

internal class ChatInviteInbox(private val store: ChatInviteStore, private val io: CoroutineDispatcher) {
    private val mutex = Mutex()
    private var snapshot: ChatInviteState? = null
    private var inFlight: PendingChatInvite? = null
    private val revision = MutableStateFlow(0L)

    fun readyToReplay(mainGraphActive: Flow<Boolean>, activeAccount: Flow<AccountId?>): Flow<AccountId?> =
        combine(mainGraphActive, activeAccount, revision) { mainReady, account, pendingRevision ->
            if (mainReady && account != null) account to pendingRevision else null
        }.distinctUntilChanged().map { it?.first }

    suspend fun receive(
        peerAccountId: AccountId,
        activeAccount: suspend () -> AccountId?,
    ) = mutex.withLock {
        val account = activeAccount()
        val state = load()
        val pending = state.pending
        if (pending?.peerAccountId == peerAccountId && (account == null || pending.boundAccount == account)) {
            if (pending !== inFlight) revision.update { it + 1 }
            return@withLock
        }
        val install = if (state.install == InstallInviteState.Unread) InstallInviteState.SupersededByTap else state.install
        save(ChatInviteState(PendingChatInvite(peerAccountId, boundAccount = account), install))
        revision.update { it + 1 }
    }

    suspend fun needsInstallReferrer(): Boolean = mutex.withLock { load().install == InstallInviteState.Unread }

    suspend fun finishInstallReferrer(peerAccountId: AccountId?, activeAccount: suspend () -> AccountId?) = mutex.withLock {
        if (load().install != InstallInviteState.Unread) return@withLock

        val pending = peerAccountId?.let { PendingChatInvite(it, boundAccount = activeAccount()) }
        save(ChatInviteState(pending, InstallInviteState.Read))
        if (pending != null) revision.update { it + 1 }
    }

    suspend fun replay(
        account: AccountId,
        resolve: suspend (AccountId) -> ChatInviteDestination,
        isCurrent: suspend () -> Boolean,
        openChat: (ChatFeedPayload) -> Boolean,
    ): ChatInviteReplay {
        val current = mutex.withLock {
            val state = load()
            val pending = state.pending ?: return ChatInviteReplay.Skipped
            when (pending.boundAccount) {
                account -> pending
                null -> pending.copy(boundAccount = account).also { save(state.copy(pending = it)) }
                else -> {
                    save(state.copy(pending = null))
                    return ChatInviteReplay.Skipped
                }
            }.also { inFlight = it }
        }
        try {
            val destination = resolve(current.peerAccountId)

            return mutex.withLock {
                val state = load()
                if (state.pending !== current || !isCurrent()) return@withLock ChatInviteReplay.Skipped
                when (destination) {
                    ChatInviteDestination.TryAgain -> {
                        save(state.copy(pending = null))
                        ChatInviteReplay.TryAgain
                    }
                    ChatInviteDestination.Unavailable -> {
                        save(state.copy(pending = null))
                        ChatInviteReplay.Unavailable
                    }
                    is ChatInviteDestination.Chat -> {
                        if (!openChat(destination.payload)) return@withLock ChatInviteReplay.Skipped
                        save(state.copy(pending = null))
                        ChatInviteReplay.Opened
                    }
                }
            }
        } finally {
            withContext(NonCancellable) { mutex.withLock { if (inFlight === current) inFlight = null } }
        }
    }

    private suspend fun load(): ChatInviteState = snapshot ?: withContext(io) { store.read() }.also { snapshot = it }

    private suspend fun save(state: ChatInviteState) = withContext(io + NonCancellable) {
        store.write(state)
        snapshot = state
    }
}
