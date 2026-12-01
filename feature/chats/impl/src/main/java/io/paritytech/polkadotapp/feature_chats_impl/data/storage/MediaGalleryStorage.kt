package io.paritytech.polkadotapp.feature_chats_impl.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import javax.inject.Inject

class MediaGalleryStorage @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: CoroutineDispatchers
) {
    private val contentResolver = context.contentResolver

    // Attachments are stored under generated names, so the resolver may only know them as application/octet-stream.
    // The message already tells whether it is a photo or a video, which is enough for the gallery and share targets.
    fun mimeTypeOf(uri: Uri, fallbackMimeType: String): String {
        return contentResolver.getType(uri)
            ?.takeIf { it.startsWith(MIME_IMAGE_PREFIX) || it.startsWith(MIME_VIDEO_PREFIX) }
            ?: fallbackMimeType
    }

    suspend fun saveMedia(source: Uri, fallbackMimeType: String): Result<Uri> = withContext(dispatchers.io) {
        runCatching { createPendingEntry(source, mimeTypeOf(source, fallbackMimeType)) }
            .flatMap { target -> copyInto(source, target) }
    }

    private fun createPendingEntry(source: Uri, mimeType: String): Uri {
        val (collection, directory) = when {
            mimeType.startsWith(MIME_IMAGE_PREFIX) ->
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to Environment.DIRECTORY_PICTURES

            mimeType.startsWith(MIME_VIDEO_PREFIX) ->
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to Environment.DIRECTORY_MOVIES

            else -> throw IllegalArgumentException("Unsupported media type $mimeType")
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, source.lastPathSegment ?: "${System.currentTimeMillis()}")
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$directory/${albumName()}")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        return contentResolver.insert(collection, values)
            ?: throw IllegalStateException("MediaStore refused the insert")
    }

    private fun copyInto(source: Uri, target: Uri): Result<Uri> {
        return runCatching {
            (contentResolver.openInputStream(source) ?: throw FileNotFoundException("Cannot open $source")).use { input ->
                (contentResolver.openOutputStream(target) ?: throw FileNotFoundException("Cannot open $target")).use { output ->
                    input.copyTo(output)
                }
            }

            contentResolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            target
        }.onFailure {
            runCatching { contentResolver.delete(target, null, null) }
        }
    }

    private fun albumName(): String {
        return context.applicationInfo.loadLabel(context.packageManager).toString()
    }

    companion object {
        const val FALLBACK_IMAGE_MIME_TYPE = "image/jpeg"
        const val FALLBACK_VIDEO_MIME_TYPE = "video/mp4"

        private const val MIME_IMAGE_PREFIX = "image/"
        private const val MIME_VIDEO_PREFIX = "video/"
    }
}
