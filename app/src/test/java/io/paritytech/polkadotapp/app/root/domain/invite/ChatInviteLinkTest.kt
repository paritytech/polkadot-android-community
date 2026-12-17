package io.paritytech.polkadotapp.app.root.domain.invite

import io.paritytech.polkadotapp.common.domain.model.intoAccountId
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteIntake
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteLink
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatInviteLinkTest {
    private val host = "invite.example.com"
    private val link = ChatInviteLink(host)
    private val accountHex = "0123456789abcdef".repeat(4)
    private val accountId = byteArrayOf(1, 35, 69, 103, -119, -85, -51, -17).let { octets ->
        ByteArray(32) { octets[it % octets.size] }.intoAccountId()
    }

    @Test
    fun `shares and decodes the canonical 32-byte contact ID`() {
        val url = "https://invite.example.com/chat/v1/$accountHex"
        assertEquals(url, link.format(accountId))
        assertEquals(ChatInviteIntake.Received(accountId), link.parse(url, host))
    }

    @Test
    fun `hostname and scheme are case insensitive without relaxing the authority check`() {
        val url = "HTTPS://${host.uppercase()}/chat/v1/$accountHex"
        assertEquals(ChatInviteIntake.Received(accountId), link.parse(url, host.uppercase()))
        assertEquals(ChatInviteIntake.Malformed, link.parse("https://$host./chat/v1/$accountHex", "$host."))
    }

    @Test
    fun `configured host consumes malformed invites without falling through to generic links`() {
        val invalidLinks = listOf(
            "http://$host/chat/v1/$accountHex",
            "https://user@$host/chat/v1/$accountHex",
            "https://$host:443/chat/v1/$accountHex",
            "https://$host/chat/v1/$accountHex?",
            "https://$host/chat/v1/$accountHex?name=friend",
            "https://$host/chat/v1/$accountHex#",
            "https://$host/chat/v1/$accountHex/",
            "https://$host/chat/v1/extra/$accountHex",
            "https://$host/chat/v1/$accountHex%2F",
            "https://$host/chat/v1/%30${accountHex.drop(1)}",
            "https://$host/v1/$accountHex",
            "https://$host/chat/v2/$accountHex",
            "https://$host/chat/v1/${accountHex.dropLast(1)}",
            "https://$host/chat/v1/${accountHex}a",
            "https://$host/chat/v1/${accountHex.dropLast(1)}é",
            "https://$host/chat/v1/0x$accountHex",
            "https://$host/chat/v1/${accountHex.uppercase()}",
        )
        for (url in invalidLinks) {
            assertEquals(url, ChatInviteIntake.Malformed, link.parse(url, host))
        }
    }

    @Test
    fun `other hosts and an unconfigured build leave existing deep links alone`() {
        assertEquals(ChatInviteIntake.Unrelated, link.parse("polkadotapp://chat?chatId=one", "chat"))
        assertEquals(ChatInviteIntake.Unrelated, link.parse("https://sub.$host/chat/v1/$accountHex", "sub.$host"))
        assertEquals(ChatInviteIntake.Unrelated, ChatInviteLink("").parse("https://$host/chat/v1/$accountHex", host))
    }
}
