package io.paritytech.polkadotapp.feature_chats_impl.presentation.mediaViewer

import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.common.presentation.formatters.time.TimeFormatter
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.presentation.sharing.SharingManager
import io.paritytech.polkadotapp.common.utils.ContentSharing
import io.paritytech.polkadotapp.common.utils.flowOf
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.shareInBackground
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatFeedPayload
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatMessageUiModel
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.toOpenChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.domain.mediaViewer.ChatMediaViewerInteractor
import io.paritytech.polkadotapp.feature_chats_impl.domain.originDisplay.MessageOriginDisplayResolver
import io.paritytech.polkadotapp.feature_chats_impl.presentation.feed.models.toUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import kotlin.time.ExperimentalTime
import io.paritytech.polkadotapp.common.R as RCommon

@OptIn(ExperimentalTime::class)
@HiltViewModel
class ChatMediaViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timeFormatter: TimeFormatter,
    private val timeProvider: TimeProvider,
    private val interactor: ChatMediaViewerInteractor,
    private val sharingManager: SharingManager
) : BaseViewModel(), ChatMediaViewerContract {
    private val openChatRequest = savedStateHandle.getPayload<ChatFeedPayload>().toOpenChatRequest()

    private val originDisplayResolver = flowOf { interactor.getOriginDisplayResolver(openChatRequest) }
        .shareInBackground()

    private val viewedMessage = MutableStateFlow<ChatMessageUiModel.Multimedia?>(null)
    private val controlsVisible = MutableStateFlow(true)
    private val isSaving = MutableStateFlow(false)

    override val state = combine(viewedMessage, controlsVisible, originDisplayResolver) { message, controlsVisible, resolver ->
        message?.toUiState(controlsVisible, resolver)
    }.stateIn(
        scope = this,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    override fun open(message: ChatMessageUiModel.Multimedia) {
        if (!message.isOpenable()) return

        controlsVisible.value = true
        viewedMessage.value = message
    }

    override fun onMediaTap() {
        controlsVisible.update { !it }
    }

    override fun onControlsVisibilityChange(visible: Boolean) {
        controlsVisible.value = visible
    }

    override fun onSaveClick() {
        val message = viewedMessage.value ?: return
        val media = message.uri ?: return
        if (!isSaving.compareAndSet(expect = false, update = true)) return

        launchUnit {
            try {
                interactor.saveToGallery(media, isVideo = message.isVideo())
                    .onSuccess { showMessage(RCommon.string.chat_media_viewer_saved) }
                    .onFailure { showPresentationError(ChatMediaViewerError.SaveFailed(it)) }
            } finally {
                isSaving.value = false
            }
        }
    }

    override fun onShareClick() {
        val message = viewedMessage.value ?: return
        val media = message.uri ?: return
        val file = interactor.shareableFile(media, isVideo = message.isVideo())

        sharingManager.shareContent(ContentSharing.file(uri = file.uri, mimeType = file.mimeType))
    }

    override fun onCloseClick() {
        viewedMessage.value = null
    }

    private fun ChatMessageUiModel.Multimedia.isVideo(): Boolean {
        return type is ChatMessageUiModel.Multimedia.MultimediaType.Video
    }

    private fun ChatMessageUiModel.Multimedia.toUiState(
        controlsVisible: Boolean,
        resolver: MessageOriginDisplayResolver
    ): ChatMediaViewerUiState? {
        return uri?.let { media ->
            val sender = resolver.displayOf(origin)

            ChatMediaViewerUiState(
                messageId = id,
                media = media,
                kind = when (type) {
                    is ChatMessageUiModel.Multimedia.MultimediaType.Image -> ChatMediaViewerUiState.Kind.IMAGE
                    is ChatMessageUiModel.Multimedia.MultimediaType.Video -> ChatMediaViewerUiState.Kind.VIDEO
                },
                aspectRatio = (type as? ChatMessageUiModel.Multimedia.MultimediaType.Image)
                    ?.takeIf { it.width > 0 && it.height > 0 }
                    ?.let { it.width.toFloat() / it.height.toFloat() },
                senderName = sender.name,
                senderAvatar = sender.avatar.toUi(),
                sentDate = timeFormatter.formatChatDateSeparator(timestamp, timeProvider.now().toEpochMilliseconds()),
                sentTime = timeFormatter.formatTime(timestamp),
                controlsVisible = controlsVisible
            )
        }
    }
}
