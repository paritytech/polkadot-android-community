package io.paritytech.polkadotapp.feature_device_sync_impl.domain.transfer.connection

import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.common.utils.flowOf
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.transfer.DeviceTransferConstants
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.transfer.raceFirst
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.transfer.session.DeviceTransferRole
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.transfer.session.DeviceTransferSession
import io.paritytech.polkadotapp.tools_media_connection_api.domain.DataTransport
import io.paritytech.polkadotapp.tools_media_connection_api.domain.PeerChannel
import io.paritytech.polkadotapp.tools_media_connection_api.domain.PeerChannelFactory
import io.paritytech.polkadotapp.tools_media_connection_api.domain.PeerConnectionLogger
import io.paritytech.polkadotapp.tools_media_connection_api.domain.models.MediaConfiguration
import io.paritytech.polkadotapp.tools_media_connection_api.domain.models.isTerminal
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

class DeviceTransferConnector @Inject constructor(
    private val peerChannelFactory: PeerChannelFactory,
    private val timeProvider: TimeProvider,
) {
    suspend fun connect(
        session: DeviceTransferSession,
        onConnectionLost: () -> Unit,
        useChannel: suspend (DataTransport) -> Unit,
    ): DeviceTransferConnectionResult {
        return when (session.role) {
            DeviceTransferRole.SENDER -> connectUntilFinished(session, onConnectionLost, useChannel)
            DeviceTransferRole.RECEIVER -> raceFirst(
                { connectUntilFinished(session, onConnectionLost, useChannel) },
                { awaitRejection(session) },
            )
        }
    }

    private suspend fun connectUntilFinished(
        session: DeviceTransferSession,
        onConnectionLost: () -> Unit,
        useChannel: suspend (DataTransport) -> Unit,
    ): DeviceTransferConnectionResult {
        var disconnectedSince = timeProvider.now()

        while (timeProvider.now() - disconnectedSince < DeviceTransferConstants.STATEMENT_LIFETIME) {
            val attempt = runCancellableCatching { connectOnce(session, useChannel) }
                .onFailure { Timber.w(it, "Device transfer ${session.requestId}: connection attempt failed") }
                .getOrDefault(ConnectionAttempt.NOT_OPENED)

            when (attempt) {
                ConnectionAttempt.FINISHED -> return DeviceTransferConnectionResult.FINISHED
                ConnectionAttempt.DROPPED -> {
                    disconnectedSince = timeProvider.now()
                    onConnectionLost()
                }

                ConnectionAttempt.NOT_OPENED -> Unit
            }

            delay(RECONNECT_DELAY)
        }

        Timber.w("Device transfer ${session.requestId}: no connection for ${DeviceTransferConstants.STATEMENT_LIFETIME}")
        return DeviceTransferConnectionResult.TIMED_OUT
    }

    private suspend fun connectOnce(
        session: DeviceTransferSession,
        useChannel: suspend (DataTransport) -> Unit,
    ): ConnectionAttempt {
        session.signaling.activeOfferId()?.let(session.signaling::sendReconnected)

        val channel = peerChannelFactory.createSingleConnection(
            signaling = session.signaling,
            mediaConfiguration = MediaConfiguration.None,
            scope = session.createChannelScope(),
            isInitiator = session.role == DeviceTransferRole.SENDER,
            logger = PeerConnectionLogger("device-transfer:${session.requestId}"),
        )
        channel.startConnection()

        return try {
            raceFirst(
                { runChannel(session, channel, useChannel) },
                { awaitChannelEnd(channel) },
                { awaitReconnectRequest(session) },
            )
        } finally {
            channel.dispose()
        }
    }

    private suspend fun runChannel(
        session: DeviceTransferSession,
        channel: PeerChannel,
        useChannel: suspend (DataTransport) -> Unit,
    ): ConnectionAttempt {
        return runCancellableCatching { useChannel(channel.dataTransport) }
            .logFailure("Device transfer ${session.requestId}: the run over the channel failed")
            .fold(
                onSuccess = { ConnectionAttempt.FINISHED },
                onFailure = { if (channel.dataTransport.isOpen()) ConnectionAttempt.DROPPED else ConnectionAttempt.NOT_OPENED },
            )
    }

    private suspend fun awaitChannelEnd(channel: PeerChannel): ConnectionAttempt {
        if (!channel.awaitOpen()) return ConnectionAttempt.NOT_OPENED

        channel.connectionState.first { it.isTerminal() }
        return ConnectionAttempt.DROPPED
    }

    private suspend fun awaitReconnectRequest(session: DeviceTransferSession): ConnectionAttempt {
        session.signaling.awaitReconnectRequest()
        return ConnectionAttempt.DROPPED
    }

    private suspend fun awaitRejection(session: DeviceTransferSession): DeviceTransferConnectionResult {
        session.awaitRejection()
        return DeviceTransferConnectionResult.REJECTED
    }

    private suspend fun PeerChannel.awaitOpen(): Boolean {
        return withTimeoutOrNull(CONNECT_TIMEOUT) {
            val opened = flowOf {
                dataTransport.awaitOpen()
                true
            }
            val failed = connectionState.filter { it.isTerminal() }.map { false }

            merge(opened, failed).first()
        } ?: false
    }

    private enum class ConnectionAttempt {
        FINISHED,
        DROPPED,
        NOT_OPENED,
    }

    private companion object {
        val CONNECT_TIMEOUT = 45.seconds
        val RECONNECT_DELAY = 5.seconds
    }
}
