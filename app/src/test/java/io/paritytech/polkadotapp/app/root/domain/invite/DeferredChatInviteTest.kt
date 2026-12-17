package io.paritytech.polkadotapp.app.root.domain.invite

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.intoAccountId
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatId
import io.paritytech.polkadotapp.feature_chats_api.domain.model.OpenChatRequest
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatFeedPayload
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.toOpenChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteLink
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

class DeferredChatInviteTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val link = ChatInviteLink("invite.example.com")
    private val alice = ByteArray(32) { 0x01 }.intoAccountId()
    private val bob = ByteArray(32) { 0x02 }.intoAccountId()
    private val carol = ByteArray(32) { 0x03 }.intoAccountId()
    private val bobUrl = "https://invite.example.com/chat/v1/${"02".repeat(32)}"

    @Test
    fun `a canonical referrer survives onboarding and restart and opens its chat once`() = runTest {
        var reads = 0
        val first = DeferredChatInvite(link, newInbox()) {
            reads++
            InstallReferrerRead.Read(bobUrl)
        }
        first.recover { null }
        first.recover { error("The same launch must not recover the invite twice") }
        assertEquals(1, reads)

        val afterRestart = newInbox()
        mustNotRead(afterRestart).recover { alice }
        assertOpens(afterRestart, bob)

        val afterConsumption = newInbox()
        mustNotRead(afterConsumption).recover { alice }
        assertNothingOpens(afterConsumption)
    }

    @Test
    fun `malformed unrelated and encoded referrers never open a chat or get read again`() = runTest {
        val rejected = listOf(
            "$bobUrl?tracker=1",
            bobUrl.replace("invite.example.com", "fake.invite.example.com"),
            bobUrl.replace(":", "%3A").replace("/", "%2F"),
            "utm_source=google-play&utm_medium=organic",
        )
        rejected.forEachIndexed { index, raw ->
            val file = File(temporaryFolder.root, "malformed-$index")
            val initial = newInbox(file)
            DeferredChatInvite(link, initial) { InstallReferrerRead.Read(raw) }
                .recover { error("Invalid data must not be bound to an account") }
            assertNothingOpens(initial)
            val afterRestart = newInbox(file)
            mustNotRead(afterRestart).recover { alice }
            assertNothingOpens(afterRestart)
        }
    }

    @Test
    fun `a successful response with no payload is terminal and does not open a chat`() = runTest {
        val inbox = newInbox()
        DeferredChatInvite(link, inbox) { InstallReferrerRead.Read(null) }.recover { alice }
        val afterRestart = newInbox()
        mustNotRead(afterRestart).recover { alice }
        assertNothingOpens(afterRestart)
    }

    @Test
    fun `a late referrer cannot reopen a tapped chat that was already consumed`() = runTest {
        val inbox = newInbox()
        val requested = CompletableDeferred<Unit>()
        val response = CompletableDeferred<InstallReferrerRead>()
        val recovery = async {
            DeferredChatInvite(link, inbox) {
                requested.complete(Unit)
                response.await()
            }.recover { alice }
        }
        requested.await()
        inbox.receive(carol) { alice }
        assertOpens(inbox, carol)
        response.complete(InstallReferrerRead.Read(bobUrl))
        recovery.await()
        assertNothingOpens(inbox)

        val afterRestart = newInbox()
        mustNotRead(afterRestart).recover { alice }
        assertNothingOpens(afterRestart)
    }

    @Test
    fun `a fresh tap replaces an already stored referrer before the chat opens`() = runTest {
        val inbox = newInbox()
        DeferredChatInvite(link, inbox) { InstallReferrerRead.Read(bobUrl) }.recover { null }
        inbox.receive(carol) { alice }

        val afterRestart = newInbox()
        mustNotRead(afterRestart).recover { alice }
        assertOpens(afterRestart, carol)
        assertNothingOpens(newInbox())
    }

    @Test
    fun `a timeout and a transient error can recover within the retry budget`() = runTest {
        val inbox = newInbox()
        var reads = 0
        val recovery = DeferredChatInvite(link, inbox) {
            when (++reads) {
                1 -> awaitCancellation()
                2 -> InstallReferrerRead.Retry
                3 -> InstallReferrerRead.Read(bobUrl)
                else -> error("The retry budget was exhausted")
            }
        }
        recovery.recover { alice }
        assertEquals(3, reads)
        assertOpens(inbox, bob)
    }

    @Test
    fun `transient exhaustion is bounded per launch and a restart can recover`() = runTest {
        var reads = 0
        val inbox = newInbox()
        val recovery = DeferredChatInvite(link, inbox) {
            reads++
            InstallReferrerRead.Retry
        }
        recovery.recover { alice }
        recovery.recover { alice }
        assertEquals(3, reads)
        assertNothingOpens(inbox)

        val afterRestart = newInbox()
        DeferredChatInvite(link, afterRestart) { InstallReferrerRead.Read(bobUrl) }.recover { alice }
        assertOpens(afterRestart, bob)
    }

    @Test
    fun `an unavailable Play service does not loop or mark a response as read`() = runTest {
        var reads = 0
        val inbox = newInbox()
        DeferredChatInvite(link, inbox) {
            reads++
            InstallReferrerRead.Unavailable
        }.recover { alice }
        assertEquals(1, reads)
        assertNothingOpens(inbox)

        val afterRestart = newInbox()
        DeferredChatInvite(link, afterRestart) { InstallReferrerRead.Read(bobUrl) }.recover { alice }
        assertOpens(afterRestart, bob)
    }

    @Test
    fun `failure to persist a valid invite does not consume the referrer`() = runTest {
        val absentDirectory = File(temporaryFolder.root, "missing")
        val file = File(absentDirectory, "pending")
        val recovery = DeferredChatInvite(link, newInbox(file)) { InstallReferrerRead.Read(bobUrl) }
        assertTrue(runCatching { recovery.recover { alice } }.exceptionOrNull() is IOException)
        assertTrue(absentDirectory.mkdir())

        val afterRestart = newInbox(file)
        DeferredChatInvite(link, afterRestart) { InstallReferrerRead.Read(bobUrl) }.recover { alice }
        assertOpens(afterRestart, bob)
    }

    @Test
    fun `a pending legacy explicit tap survives upgrade and suppresses the install read`() = runTest {
        val file = File(temporaryFolder.root, "pending")
        DataOutputStream(file.outputStream()).use { legacy ->
            legacy.write(carol.value)
            legacy.writeBoolean(true)
            legacy.write(alice.value)
        }

        val upgraded = newInbox()
        mustNotRead(upgraded).recover { alice }
        assertOpens(upgraded, carol)
        val afterConsumption = newInbox()
        mustNotRead(afterConsumption).recover { alice }
        assertNothingOpens(afterConsumption)
    }

    @Test
    fun `an empty legacy file still suppresses the install read after a tap was consumed`() = runTest {
        temporaryFolder.newFile("pending")
        val inbox = newInbox()
        mustNotRead(inbox).recover { alice }
        assertNothingOpens(inbox)
    }

    private fun TestScope.newInbox(file: File = File(temporaryFolder.root, "pending")): ChatInviteInbox =
        ChatInviteInbox(ChatInviteStore(file), StandardTestDispatcher(testScheduler))

    private fun mustNotRead(inbox: ChatInviteInbox): DeferredChatInvite = DeferredChatInvite(link, inbox) {
        error("The durable decision must prevent another Play service read")
    }

    private suspend fun assertOpens(inbox: ChatInviteInbox, peer: AccountId) {
        val outcome = inbox.replay(
            alice,
            resolve = {
                assertEquals(peer, it)
                ChatInviteDestination.Chat(ChatFeedPayload.existingContactChat(it))
            },
            isCurrent = { true },
            openChat = {
                assertEquals(ChatId.fromContact(peer), (it.toOpenChatRequest() as OpenChatRequest.ExistingChat).chatId)
                true
            },
        )
        assertEquals(ChatInviteReplay.Opened, outcome)
    }

    private suspend fun assertNothingOpens(inbox: ChatInviteInbox) {
        val outcome = inbox.replay(
            alice,
            resolve = { error("No invite should reach the chat resolver") },
            isCurrent = { true },
            openChat = { error("No chat should open") },
        )
        assertEquals(ChatInviteReplay.Skipped, outcome)
    }
}
