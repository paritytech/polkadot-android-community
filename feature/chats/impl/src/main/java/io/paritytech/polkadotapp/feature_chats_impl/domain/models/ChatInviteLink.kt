package io.paritytech.polkadotapp.feature_chats_impl.domain.models

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import java.net.URI
import java.net.URISyntaxException

sealed interface ChatInviteIntake {
    data object Unrelated : ChatInviteIntake
    data object Malformed : ChatInviteIntake
    data class Received(val peerAccountId: AccountId) : ChatInviteIntake
}

class ChatInviteLink(private val host: String) {
    val enabled: Boolean get() = host.isNotEmpty()

    fun format(accountId: AccountId): String {
        check(enabled)
        require(accountId.value.size == 32)
        return "https://$host$PathPrefix${accountId.value.toHexString()}"
    }

    fun parse(rawUrl: String, incomingHost: String? = host): ChatInviteIntake {
        if (!enabled || !host.equals(incomingHost?.removeSuffix("."), ignoreCase = true)) return ChatInviteIntake.Unrelated

        val uri = try {
            URI(rawUrl)
        } catch (_: URISyntaxException) {
            return ChatInviteIntake.Malformed
        }
        val path = uri.rawPath ?: return ChatInviteIntake.Malformed
        if (!"https".equals(uri.scheme, ignoreCase = true) || !host.equals(uri.rawAuthority, ignoreCase = true) ||
            uri.rawQuery != null || uri.rawFragment != null || !path.startsWith(PathPrefix)
        ) {
            return ChatInviteIntake.Malformed
        }
        val accountHex = path.substring(PathPrefix.length)
        if (!AccountHex.matches(accountHex)) return ChatInviteIntake.Malformed
        return ChatInviteIntake.Received(DataByteArray.fromHex(accountHex))
    }

    private companion object {
        const val PathPrefix = "/chat/v1/"
        val AccountHex = Regex("[0-9a-f]{64}")
    }
}
