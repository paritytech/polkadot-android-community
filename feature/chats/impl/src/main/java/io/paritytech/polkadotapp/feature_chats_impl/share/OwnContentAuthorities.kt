package io.paritytech.polkadotapp.feature_chats_impl.share

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val AUTHORITY_SEPARATOR = ";"

@Singleton
class OwnContentAuthorities @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val authorities: Set<String> by lazy {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS)
            .providers.orEmpty()
            .flatMap { it.authority.orEmpty().split(AUTHORITY_SEPARATOR) }
            .toSet()
    }

    fun isThirdPartyContent(uri: Uri): Boolean = uri.isThirdPartyContent(authorities)
}
