package io.paritytech.polkadotapp.feature_chats_impl.presentation.mediaViewer

import io.paritytech.polkadotapp.common.presentation.ui.errors.PresentationError
import io.paritytech.polkadotapp.common.presentation.ui.errors.PresentationThrowable
import io.paritytech.polkadotapp.common.presentation.ui.errors.StringResPresentationError
import io.paritytech.polkadotapp.common.R as RCommon

sealed class ChatMediaViewerError(cause: Throwable) : PresentationThrowable(cause) {
    class SaveFailed(cause: Throwable) :
        ChatMediaViewerError(cause),
        PresentationError by StringResPresentationError(RCommon.string.chat_media_viewer_save_failed)
}
