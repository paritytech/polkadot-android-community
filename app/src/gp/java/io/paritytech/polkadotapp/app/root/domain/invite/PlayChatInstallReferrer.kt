package io.paritytech.polkadotapp.app.root.domain.invite

import android.content.Context
import android.os.RemoteException
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse
import com.android.installreferrer.api.InstallReferrerStateListener
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteLink
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object PlayChatInstallInviteModule {
    @Provides
    @Singleton
    fun provideDeferredChatInvite(
        @ApplicationContext context: Context,
        dispatchers: CoroutineDispatchers,
        link: ChatInviteLink,
        inbox: ChatInviteInbox,
    ): DeferredChatInvite = DeferredChatInvite(link, inbox, PlayChatInstallReferrer(context, dispatchers.io))
}

private class PlayChatInstallReferrer(private val context: Context, io: CoroutineDispatcher) : ChatInstallReferrer {
    // A synchronous Binder transaction cannot be interrupted. Awaiting a separate job lets the timeout still close the connection.
    private val scope = CoroutineScope(SupervisorJob() + io)

    override suspend fun read(): InstallReferrerRead {
        val connection = scope.async { readConnection() }
        return try {
            connection.await()
        } finally {
            connection.cancel()
        }
    }

    private suspend fun readConnection(): InstallReferrerRead {
        val client = InstallReferrerClient.newBuilder(context).build()
        val setup = CompletableDeferred<Int>()
        val disconnected = CompletableDeferred<Unit>()
        try {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    setup.complete(responseCode)
                }

                override fun onInstallReferrerServiceDisconnected() {
                    disconnected.complete(Unit)
                    setup.complete(InstallReferrerResponse.SERVICE_DISCONNECTED)
                }
            })
            return when (setup.await()) {
                InstallReferrerResponse.OK -> {
                    val request = scope.async { readPayload(client) }
                    try {
                        select {
                            disconnected.onAwait { InstallReferrerRead.Retry }
                            request.onAwait { it }
                        }
                    } finally {
                        request.cancel()
                    }
                }
                InstallReferrerResponse.SERVICE_DISCONNECTED,
                InstallReferrerResponse.SERVICE_UNAVAILABLE,
                -> InstallReferrerRead.Retry
                else -> InstallReferrerRead.Unavailable
            }
        } finally {
            try {
                client.endConnection()
            } catch (_: IllegalArgumentException) {
                // The library can retain a ServiceConnection even if Android rejected the bind.
            }
        }
    }

    private fun readPayload(client: InstallReferrerClient): InstallReferrerRead = try {
        InstallReferrerRead.Read(client.installReferrer.installReferrer)
    } catch (_: RemoteException) {
        InstallReferrerRead.Retry
    } catch (_: IllegalStateException) {
        InstallReferrerRead.Retry
    }
}
