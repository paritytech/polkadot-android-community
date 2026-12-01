package io.paritytech.polkadotapp.feature_chats_impl.presentation.mediaViewer

import android.net.Uri
import io.paritytech.polkadotapp.design.components.avatar.AvatarUiModel
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatMessageId
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatMessageUiModel
import kotlinx.coroutines.flow.StateFlow

interface ChatMediaViewerContract {
    val state: StateFlow<ChatMediaViewerUiState?>

    fun open(message: ChatMessageUiModel.Multimedia)
    fun onMediaTap()
    fun onControlsVisibilityChange(visible: Boolean)
    fun onSaveClick()
    fun onShareClick()
    fun onCloseClick()
}

data class ChatMediaViewerUiState(
    val messageId: ChatMessageId,
    val media: Uri,
    val kind: Kind,
    val aspectRatio: Float?,
    val senderName: String,
    val senderAvatar: AvatarUiModel,
    val sentDate: String,
    val sentTime: String,
    val controlsVisible: Boolean
) {
    enum class Kind { IMAGE, VIDEO }
}
