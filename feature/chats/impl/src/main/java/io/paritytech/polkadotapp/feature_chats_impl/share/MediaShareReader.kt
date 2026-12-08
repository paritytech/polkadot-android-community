package io.paritytech.polkadotapp.feature_chats_impl.share

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.IntentCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ShareSessionId
import io.paritytech.polkadotapp.feature_chats_impl.presentation.shareToChat.ShareToChatPayload
import javax.inject.Inject

private const val AUTHORITY_SEPARATOR = ";"

class MediaShareReader @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val ownAuthorities: Set<String> by lazy(LazyThreadSafetyMode.NONE) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS)
            .providers.orEmpty()
            .flatMap { it.authority.orEmpty().split(AUTHORITY_SEPARATOR) }
            .toSet()
    }

    fun canRead(intent: Intent): Boolean {
        return intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_SEND_MULTIPLE
    }

    fun read(intent: Intent): ShareToChatPayload {
        return ShareToChatPayload(
            sessionId = ShareSessionId.new().value,
            sources = intent.sharedStreams().filter { it.isThirdPartyContent(ownAuthorities) },
            declaredMimeType = intent.type,
        )
    }

    private fun Intent.sharedStreams(): List<Uri> {
        val streams = when (action) {
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
                .orEmpty()
                .filterNotNull()

            else -> listOfNotNull(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))
        }

        return streams.ifEmpty { clipDataUris() }.distinct()
    }

    private fun Intent.clipDataUris(): List<Uri> {
        val clip = clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    }
}

internal fun Uri.isThirdPartyContent(ownAuthorities: Set<String>): Boolean {
    return isThirdPartyContent(scheme = scheme, authority = authority, ownAuthorities = ownAuthorities)
}

// A `0@` or `0%40` user prefix still resolves to our own provider, so it is dropped the way ContentResolver drops it.
internal fun isThirdPartyContent(scheme: String?, authority: String?, ownAuthorities: Set<String>): Boolean {
    val providerAuthority = authority?.substringAfterLast('@') ?: return false
    return scheme == ContentResolver.SCHEME_CONTENT && providerAuthority !in ownAuthorities
}
