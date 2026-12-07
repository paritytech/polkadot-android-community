package io.paritytech.polkadotapp.feature_chats_impl.presentation.mediaViewer

import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatMessageUiModel
import io.paritytech.polkadotapp.feature_chats_impl.presentation.mediaViewer.models.ChatMediaViewerUiState
import kotlinx.coroutines.flow.StateFlow

interface ChatMediaViewerContract {
    val state: StateFlow<ChatMediaViewerUiState?>

    fun onMediaClick(message: ChatMessageUiModel.Multimedia)
    fun onViewerClick()
    fun onControlsVisibilityChange(visible: Boolean)
    fun onSaveClick()
    fun onShareClick()
    fun onCloseClick()
}
