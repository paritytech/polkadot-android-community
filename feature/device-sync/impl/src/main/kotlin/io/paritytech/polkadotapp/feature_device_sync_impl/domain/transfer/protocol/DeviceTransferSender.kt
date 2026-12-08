package io.paritytech.polkadotapp.feature_device_sync_impl.domain.transfer.protocol

import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.AbortReasonScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.DeviceTransferControlScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.SyncMessageScale
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.fileTransfer.SyncFileChannelRegistry
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.fileTransfer.SyncFileTransfer
import io.paritytech.polkadotapp.feature_device_sync_impl.domain.transfer.raceFirst
import io.paritytech.polkadotapp.feature_statement_store_api.domain.OurDeviceKeypairProvider
import io.paritytech.polkadotapp.tools_media_connection_api.domain.DataTransport
import io.paritytech.polkadotapp.tools_media_connection_api.domain.DataTransportState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

class DeviceTransferSender(
    private val sequencer: DeviceTransferSenderSequencer,
    private val ourDeviceKeypairProvider: OurDeviceKeypairProvider,
    private val fileTransferFactory: SyncFileTransfer.Factory,
) {
    private companion object {
        const val FILE_PEER_LOG_ID = "device-transfer-receiver"
    }

    private val cancelRequest = CompletableDeferred<Unit>()
    private val fileChannels = SyncFileChannelRegistry()

    fun cancel() {
        cancelRequest.complete(Unit)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun run(transport: DataTransport): DeviceTransferSenderOutcome = transport.state
        .filter { it == DataTransportState.Open }
        .mapLatest { runOverConnection(transport) }
        .first()

    private suspend fun runOverConnection(transport: DataTransport): DeviceTransferSenderOutcome = raceFirst(
        { awaitReceiverEnd(transport) },
        { awaitCancelRequest(transport) },
        { serveFiles(transport) },
        { sendFromResume(transport) },
    )

    private suspend fun awaitReceiverEnd(transport: DataTransport): DeviceTransferSenderOutcome {
        return transport.subscribeControls()
            .mapNotNull { control -> control.toSenderOutcome() }
            .first()
    }

    private suspend fun serveFiles(transport: DataTransport): Nothing {
        fileTransferFactory.createForDeviceTransfer(transport, FILE_PEER_LOG_ID, fileChannels).run()
        awaitCancellation()
    }

    private suspend fun sendFromResume(transport: DataTransport): Nothing = coroutineScope {
        val acks = Channel<UInt>(Channel.UNLIMITED)

        launch(start = CoroutineStart.UNDISPATCHED) {
            transport.subscribeSyncMessages().collect { message ->
                if (message is SyncMessageScale.Ack) acks.send(message.ack.id)
            }
        }

        val resume = transport.subscribeControls().filterIsInstance<DeviceTransferControlScale.Resume>().first()
        sendSteps(transport, sequencer.stepsFrom(resume.fromTimePoint), acks)
        awaitCancellation()
    }

    private suspend fun sendSteps(
        transport: DataTransport,
        steps: Flow<DeviceTransferSenderStep>,
        acks: ReceiveChannel<UInt>,
    ) {
        steps.collect { step ->
            when (step) {
                is DeviceTransferSenderStep.Started -> {
                    val deviceKey = ourDeviceKeypairProvider.get().privateKey.bytes.value
                    transport.sendControl(DeviceTransferControlScale.SenderStarted(deviceKey, step.totalChanges.toUInt()))
                }

                is DeviceTransferSenderStep.Update -> {
                    transport.sendSyncMessage(SyncMessageScale.Update(step.update))
                    awaitAck(step.update.id, acks)
                }
            }
        }

        transport.sendControl(DeviceTransferControlScale.SenderCompleted)
    }

    private suspend fun awaitAck(updateId: UInt, acks: ReceiveChannel<UInt>) {
        do {
            val ackedId = acks.receive()
        } while (ackedId != updateId)
    }

    private suspend fun awaitCancelRequest(transport: DataTransport): DeviceTransferSenderOutcome {
        cancelRequest.await()
        transport.sendControl(DeviceTransferControlScale.Abort(AbortReasonScale.USER_CANCELLED))
        return DeviceTransferSenderOutcome.Cancelled
    }

    private fun DeviceTransferControlScale.toSenderOutcome(): DeviceTransferSenderOutcome? = when (this) {
        DeviceTransferControlScale.ReceiverCompleted -> DeviceTransferSenderOutcome.Completed
        is DeviceTransferControlScale.Abort -> DeviceTransferSenderOutcome.AbortedByReceiver(reason.toDomain())
        is DeviceTransferControlScale.SenderStarted,
        DeviceTransferControlScale.SenderCompleted,
        is DeviceTransferControlScale.Resume -> null
    }
}
