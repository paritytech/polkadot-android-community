package io.paritytech.polkadotapp.feature_device_sync_impl.domain.fileTransfer

import io.paritytech.polkadotapp.common.utils.InformationSize
import io.paritytech.polkadotapp.common.utils.InformationSize.Companion.bytes
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_device_sync_api.domain.SiblingFile
import io.paritytech.polkadotapp.feature_device_sync_api.domain.SiblingFileOutcome
import io.paritytech.polkadotapp.feature_device_sync_api.domain.SiblingFileRequest
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FileAvailabilityScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FileChunkScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FileHeaderScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FileReferenceScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FileRequestItemScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FileUnavailableReasonScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FileUnavailableScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FilesAvailabilityRequestScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.FilesRequestScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.MessageAttachmentIdScale
import io.paritytech.polkadotapp.feature_device_sync_impl.data.model.scale.SyncFileMessageScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.IOException
import kotlin.time.Duration

class SyncFileRequester(
    private val sender: SyncFileSender,
    private val peerLogId: String,
    private val noResponseTimeout: Duration,
    private val scope: CoroutineScope,
) {
    private class ExpectedFile(val totalSize: InformationSize, val fileHash: ByteArray)

    private class InFlightFile(val writer: SyncFileWriter) {
        var expected: ExpectedFile? = null
        var outcome: SiblingFileOutcome? = null
    }

    private class InFlightRequest(
        val files: List<InFlightFile>,
        val onBytes: (InformationSize) -> Unit,
        val result: CompletableDeferred<List<SiblingFileOutcome>>,
    ) {
        var hasResponse = false
        var timeoutJob: Job? = null

        fun file(index: UInt): InFlightFile? = files.getOrNull(index.toInt())
    }

    private class InFlightAvailability(
        val fileCount: Int,
        val result: CompletableDeferred<List<FileAvailabilityScale>>,
    ) {
        var timeoutJob: Job? = null
    }

    private companion object {
        val NOT_STORED_AVAILABILITY = FileAvailabilityScale.Unavailable(FileUnavailableReasonScale.NOT_STORED)
    }

    private val mutex = Mutex()
    private val inFlight = mutableMapOf<UInt, InFlightRequest>()
    private val inFlightAvailability = mutableMapOf<UInt, InFlightAvailability>()
    private var nextRequestId = 0u
    private var providerMessageCount = 0L
    private var closed = false

    suspend fun request(
        requests: List<SiblingFileRequest>,
        onBytes: (InformationSize) -> Unit,
    ): List<SiblingFileOutcome> {
        if (requests.isEmpty()) return emptyList()

        val result = CompletableDeferred<List<SiblingFileOutcome>>()
        val wireRequest = mutex.withLock {
            if (closed) return requests.map { SiblingFileOutcome.Interrupted }
            startRequest(requests, onBytes, result)
        }
        scope.launch { sendRequest(wireRequest) }

        return try {
            result.await()
        } catch (e: CancellationException) {
            withContext(NonCancellable) { abandon(wireRequest.requestId) }
            throw e
        }
    }

    suspend fun requestAvailability(files: List<SiblingFile>): List<FileAvailabilityScale> {
        if (files.isEmpty()) return emptyList()

        val result = CompletableDeferred<List<FileAvailabilityScale>>()
        val wireRequest = mutex.withLock {
            if (closed) return files.map { NOT_STORED_AVAILABILITY }
            startAvailabilityRequest(files, result)
        }
        scope.launch { sendAvailabilityRequest(wireRequest) }

        return result.await()
    }

    suspend fun handle(message: SyncFileMessageScale) {
        mutex.withLock {
            providerMessageCount++

            when (message) {
                is SyncFileMessageScale.Header -> handleHeader(message.header)
                is SyncFileMessageScale.Chunk -> handleChunk(message.chunk)
                is SyncFileMessageScale.Unavailable -> handleUnavailable(message.unavailable)
                is SyncFileMessageScale.Completed -> finishRequest(message.requestId, remaining = SiblingFileOutcome.Interrupted)
                is SyncFileMessageScale.AvailabilityResponse ->
                    finishAvailability(message.response.requestId, message.response.availability)

                is SyncFileMessageScale.FilesRequest,
                is SyncFileMessageScale.CancelFilesRequest,
                is SyncFileMessageScale.AvailabilityRequest -> Unit
            }
        }
    }

    suspend fun close() {
        mutex.withLock {
            closed = true
            inFlight.keys.toList().forEach { finishRequest(it, remaining = SiblingFileOutcome.Interrupted) }
            inFlightAvailability.keys.toList().forEach { finishAvailability(it, availability = emptyList()) }
        }
    }

    private fun startRequest(
        requests: List<SiblingFileRequest>,
        onBytes: (InformationSize) -> Unit,
        result: CompletableDeferred<List<SiblingFileOutcome>>,
    ): FilesRequestScale {
        val requestId = nextRequestId++
        val files = requests.map { InFlightFile(SyncFileWriter(it.destination)) }

        inFlight[requestId] = InFlightRequest(files, onBytes, result).apply {
            timeoutJob = scope.launch { awaitResponse(requestId) }
        }

        return FilesRequestScale(
            requestId = requestId,
            files = requests.zip(files) { request, file ->
                FileRequestItemScale(request.file.toScale(), file.writer.storedBytes().inWholeBytes.toULong())
            }
        )
    }

    private fun startAvailabilityRequest(
        files: List<SiblingFile>,
        result: CompletableDeferred<List<FileAvailabilityScale>>,
    ): FilesAvailabilityRequestScale {
        val requestId = nextRequestId++

        inFlightAvailability[requestId] = InFlightAvailability(files.size, result).apply {
            timeoutJob = scope.launch { awaitAvailabilityResponse(requestId) }
        }

        return FilesAvailabilityRequestScale(requestId = requestId, files = files.map { it.toScale() })
    }

    private suspend fun sendRequest(request: FilesRequestScale) {
        sender.sendCatching(SyncFileMessageScale.FilesRequest(request))
            .onFailure { mutex.withLock { finishRequest(request.requestId, remaining = SiblingFileOutcome.Interrupted) } }
            .logFailure("SyncFileRequester: failed to send request ${request.requestId} to $peerLogId")
    }

    private suspend fun sendAvailabilityRequest(request: FilesAvailabilityRequestScale) {
        sender.sendCatching(SyncFileMessageScale.AvailabilityRequest(request))
            .onFailure { mutex.withLock { finishAvailability(request.requestId, availability = emptyList()) } }
            .logFailure("SyncFileRequester: failed to send availability request ${request.requestId} to $peerLogId")
    }

    private suspend fun awaitAvailabilityResponse(requestId: UInt) {
        delay(noResponseTimeout)

        mutex.withLock {
            if (requestId !in inFlightAvailability) return
            Timber.w("SyncFileRequester: availability request $requestId to $peerLogId got no response, treating files as not stored")
            finishAvailability(requestId, availability = emptyList())
        }
    }

    private suspend fun awaitResponse(requestId: UInt) {
        while (true) {
            val messageCountBefore = mutex.withLock { providerMessageCount }
            delay(noResponseTimeout)

            mutex.withLock {
                val request = inFlight[requestId] ?: return
                if (request.hasResponse) return

                if (providerMessageCount == messageCountBefore) {
                    Timber.w("SyncFileRequester: request $requestId to $peerLogId got no response, treating files as not stored")
                    finishRequest(requestId, remaining = SiblingFileOutcome.Unavailable(SiblingFileOutcome.Unavailable.Reason.NOT_STORED))
                    return
                }
            }
        }
    }

    private suspend fun abandon(requestId: UInt) {
        val wasInFlight = mutex.withLock { finishRequest(requestId, remaining = SiblingFileOutcome.Interrupted) }

        if (wasInFlight) {
            scope.launch {
                sender.sendCatching(SyncFileMessageScale.CancelFilesRequest(requestId))
                    .logFailure("SyncFileRequester: failed to cancel request $requestId to $peerLogId")
            }
        }
    }

    private fun handleHeader(header: FileHeaderScale) {
        val request = inFlight[header.requestId] ?: return
        val file = request.file(header.fileIndex)?.takeIf { it.outcome == null } ?: return

        markResponse(request)
        val expected = ExpectedFile(totalSize = header.totalSize.toLong().bytes, fileHash = header.fileHash)
        file.expected = expected
        request.onBytes(file.writer.storedBytes())

        if (file.writer.storedBytes() >= expected.totalSize) completeFile(request, file, expected)
    }

    private fun handleChunk(chunk: FileChunkScale) {
        val request = inFlight[chunk.requestId] ?: return
        val file = request.file(chunk.fileIndex)?.takeIf { it.outcome == null } ?: return
        val expected = file.expected ?: return

        try {
            file.writer.write(chunk.data, offset = chunk.offset.toLong().bytes)
        } catch (e: IOException) {
            Timber.e(e, "SyncFileRequester: rejected chunk of request ${chunk.requestId} file ${chunk.fileIndex}")
            file.writer.discard()
            resolveFile(request, file, SiblingFileOutcome.SizeMismatch)
            return
        }

        request.onBytes(chunk.data.size.bytes)

        if (file.writer.storedBytes() >= expected.totalSize) completeFile(request, file, expected)
    }

    private fun handleUnavailable(unavailable: FileUnavailableScale) {
        val request = inFlight[unavailable.requestId] ?: return
        val file = request.file(unavailable.fileIndex) ?: return

        resolveFile(request, file, SiblingFileOutcome.Unavailable(unavailable.reason.toOutcomeReason()))
    }

    private fun completeFile(request: InFlightRequest, file: InFlightFile, expected: ExpectedFile) {
        try {
            file.writer.finish(expected.totalSize, expected.fileHash)
            resolveFile(request, file, SiblingFileOutcome.Completed)
        } catch (e: SyncFileWriterException.HashMismatch) {
            Timber.e(e, "SyncFileRequester: a file from $peerLogId does not match its hash")
            resolveFile(request, file, SiblingFileOutcome.HashMismatch)
        } catch (e: IOException) {
            Timber.e(e, "SyncFileRequester: failed to finish a file from $peerLogId")
            resolveFile(request, file, SiblingFileOutcome.SizeMismatch)
        }
    }

    private fun resolveFile(request: InFlightRequest, file: InFlightFile, outcome: SiblingFileOutcome) {
        if (file.outcome != null) return

        markResponse(request)
        file.writer.close()
        file.outcome = outcome
    }

    private fun markResponse(request: InFlightRequest) {
        if (request.hasResponse) return

        request.hasResponse = true
        request.timeoutJob?.cancel()
    }

    private fun finishRequest(requestId: UInt, remaining: SiblingFileOutcome): Boolean {
        val request = inFlight.remove(requestId) ?: return false

        request.timeoutJob?.cancel()
        val outcomes = request.files.map { file ->
            file.writer.close()
            file.outcome ?: remaining
        }
        request.result.complete(outcomes)

        return true
    }

    private fun finishAvailability(requestId: UInt, availability: List<FileAvailabilityScale>) {
        val request = inFlightAvailability.remove(requestId) ?: return

        request.timeoutJob?.cancel()
        request.result.complete(List(request.fileCount) { availability.getOrNull(it) ?: NOT_STORED_AVAILABILITY })
    }

    private fun SiblingFile.toScale(): FileReferenceScale = when (this) {
        is SiblingFile.MessageAttachment -> FileReferenceScale.MessageAttachment(
            MessageAttachmentIdScale(messageId = messageId, identifier = identifier.value)
        )
    }

    private fun FileUnavailableReasonScale.toOutcomeReason(): SiblingFileOutcome.Unavailable.Reason = when (this) {
        FileUnavailableReasonScale.NOT_STORED -> SiblingFileOutcome.Unavailable.Reason.NOT_STORED
        FileUnavailableReasonScale.DOWNLOADING -> SiblingFileOutcome.Unavailable.Reason.DOWNLOADING
    }
}
