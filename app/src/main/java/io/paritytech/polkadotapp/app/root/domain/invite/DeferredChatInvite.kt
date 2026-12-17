package io.paritytech.polkadotapp.app.root.domain.invite

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteIntake
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

internal sealed interface InstallReferrerRead {
    data class Read(val rawUrl: String?) : InstallReferrerRead
    data object Retry : InstallReferrerRead
    data object Unavailable : InstallReferrerRead
}

internal fun interface ChatInstallReferrer {
    suspend fun read(): InstallReferrerRead
}

internal class DeferredChatInvite(
    private val link: ChatInviteLink,
    private val inbox: ChatInviteInbox,
    private val referrer: ChatInstallReferrer,
) {
    private val started = AtomicBoolean(false)

    suspend fun recover(activeAccount: suspend () -> AccountId?) {
        if (!link.enabled || !started.compareAndSet(false, true)) return

        try {
            repeat(MaxAttempts) { attempt ->
                if (!inbox.needsInstallReferrer()) return
                when (val read = withTimeoutOrNull(AttemptTimeoutMs) { referrer.read() } ?: InstallReferrerRead.Retry) {
                    is InstallReferrerRead.Read -> {
                        val invite = read.rawUrl?.let { link.parse(it) } as? ChatInviteIntake.Received
                        inbox.finishInstallReferrer(invite?.peerAccountId, activeAccount)
                        return
                    }
                    InstallReferrerRead.Retry -> if (attempt < MaxAttempts - 1) delay(RetryDelayMs)
                    InstallReferrerRead.Unavailable -> return
                }
            }
        } catch (cancelled: CancellationException) {
            started.set(false)
            throw cancelled
        }
    }

    private companion object {
        const val MaxAttempts = 3
        const val AttemptTimeoutMs = 2_000L
        const val RetryDelayMs = 250L
    }
}
