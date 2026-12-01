package io.paritytech.polkadotapp.feature_chats_impl.domain.mediaViewer

import android.net.Uri
import io.paritytech.polkadotapp.common.utils.FileSharing
import io.paritytech.polkadotapp.feature_chats_api.domain.model.OpenChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.data.storage.MediaGalleryStorage
import io.paritytech.polkadotapp.feature_chats_impl.domain.interactors.ChatFeedInteractor
import io.paritytech.polkadotapp.feature_chats_impl.domain.originDisplay.MessageOriginDisplayResolver
import javax.inject.Inject

class ChatMediaViewerInteractor @Inject constructor(
    private val mediaGalleryStorage: MediaGalleryStorage,
    private val chatFeedInteractor: ChatFeedInteractor
) {
    suspend fun getOriginDisplayResolver(request: OpenChatRequest): MessageOriginDisplayResolver {
        return chatFeedInteractor.getMessageOriginDisplayResolver(request)
    }

    suspend fun saveToGallery(media: Uri, isVideo: Boolean): Result<Unit> {
        return mediaGalleryStorage.saveMedia(media, fallbackMimeType(isVideo)).map { }
    }

    fun shareableFile(media: Uri, isVideo: Boolean): FileSharing {
        return FileSharing(media, mediaGalleryStorage.mimeTypeOf(media, fallbackMimeType(isVideo)))
    }

    private fun fallbackMimeType(isVideo: Boolean): String {
        return if (isVideo) MediaGalleryStorage.FALLBACK_VIDEO_MIME_TYPE else MediaGalleryStorage.FALLBACK_IMAGE_MIME_TYPE
    }
}
