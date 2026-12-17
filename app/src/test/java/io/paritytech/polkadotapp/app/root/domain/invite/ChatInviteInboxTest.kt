package io.paritytech.polkadotapp.app.root.domain.invite

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.intoAccountId
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatId
import io.paritytech.polkadotapp.feature_chats_api.domain.model.OpenChatRequest
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatFeedPayload
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.toOpenChatRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ChatInviteInboxTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val alice = account(1)
    private val bob = account(2)
    private val carol = account(3)
    private val bobChat = ChatFeedPayload.existingContactChat(bob)

    @Test
    fun `a cold invite survives process restart and waits for onboarding and the main graph`() = runBlocking<Unit> {
        val beforeRestart = newInbox()
        val mainGraph = MutableStateFlow(false)
        val activeAccount = MutableStateFlow<AccountId?>(null)
        beforeRestart.receive(bob) { null }
        assertNull(beforeRestart.readyToReplay(mainGraph, activeAccount).first())

        val afterRestart = newInbox()
        mainGraph.value = true
        assertNull(afterRestart.readyToReplay(mainGraph, activeAccount).first())
        activeAccount.value = alice
        mainGraph.value = false
        assertNull(afterRestart.readyToReplay(mainGraph, activeAccount).first())
        mainGraph.value = true
        val readyAccount = requireNotNull(afterRestart.readyToReplay(mainGraph, activeAccount).first())
        val outcome = afterRestart.replay(readyAccount, resolve = ::chatForBob, isCurrent = { true }, openChat = {
            assertEquals(ChatId.fromContact(bob), (it.toOpenChatRequest() as OpenChatRequest.ExistingChat).chatId)
            true
        })

        assertEquals(ChatInviteReplay.Opened, outcome)
        assertEquals(ChatInviteReplay.Skipped, assertNoPending(newInbox()))
    }

    @Test
    fun `a warm duplicate does not open a second chat while the first lookup is in flight`() = runBlocking<Unit> {
        val inbox = newInbox()
        val resolving = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val result = CompletableDeferred<ChatInviteReplay>()
        var lookups = 0
        var opened = 0
        inbox.receive(bob) { alice }
        withTimeout(2_000) {
            val replay = launch {
                inbox.readyToReplay(MutableStateFlow(true), MutableStateFlow(alice)).collectLatest { account ->
                    if (account == null) return@collectLatest
                    val outcome = inbox.replay(
                        account,
                        resolve = {
                            lookups++
                            resolving.complete(Unit)
                            release.await()
                            chatForBob(it)
                        },
                        isCurrent = { true },
                        openChat = {
                            opened++
                            true
                        },
                    )
                    result.complete(outcome)
                }
            }
            resolving.await()
            inbox.receive(bob) { alice }
            release.complete(Unit)
            assertEquals(ChatInviteReplay.Opened, result.await())
            replay.cancelAndJoin()
        }

        assertEquals(1, opened)
        assertEquals(1, lookups)
        assertEquals(ChatInviteReplay.Skipped, assertNoPending(inbox))
    }

    @Test
    fun `a newer explicit tap wins over a slow older lookup and survives a restart`() = runBlocking<Unit> {
        val inbox = newInbox()
        val resolving = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        inbox.receive(bob) { null }
        withTimeout(2_000) {
            val first = async {
                inbox.replay(
                    alice,
                    resolve = {
                        resolving.complete(Unit)
                        release.await()
                        ChatInviteDestination.Chat(bobChat)
                    },
                    isCurrent = { true },
                    openChat = { error("A stale lookup opened a chat") },
                )
            }
            resolving.await()
            inbox.receive(carol) { alice }
            release.complete(Unit)
            assertEquals(ChatInviteReplay.Skipped, first.await())
        }

        val carolChat = ChatFeedPayload.existingContactChat(carol)
        val outcome = newInbox().replay(alice, resolve = {
            assertEquals(carol, it)
            ChatInviteDestination.Chat(carolChat)
        }, isCurrent = { true }, openChat = {
            assertEquals(ChatId.fromContact(carol), (it.toOpenChatRequest() as OpenChatRequest.ExistingChat).chatId)
            true
        })
        assertEquals(ChatInviteReplay.Opened, outcome)
    }

    @Test
    fun `a tap while an account is active belongs to it even before navigation is ready`() = runBlocking<Unit> {
        newInbox().receive(bob) { alice }

        assertEquals(ChatInviteReplay.Skipped, assertNoPending(newInbox(), carol))
        assertEquals(ChatInviteReplay.Skipped, assertNoPending(newInbox(), alice))
    }

    @Test
    fun `an invite bound to the old account never opens on a replacement account`() = runBlocking<Unit> {
        val inbox = newInbox()
        inbox.receive(carol) { null }
        val oldResult = inbox.replay(
            alice,
            resolve = { ChatInviteDestination.Chat(ChatFeedPayload.existingContactChat(it)) },
            isCurrent = { false },
            openChat = { error("The old account is no longer active") },
        )

        val replacement = newInbox()
        val replacementResult = assertNoPending(replacement, bob)
        assertEquals(ChatInviteReplay.Skipped, oldResult)
        assertEquals(ChatInviteReplay.Skipped, replacementResult)
        assertEquals(ChatInviteReplay.Skipped, assertNoPending(newInbox()))
    }

    @Test
    fun `a failed lookup asks for a fresh tap rather than opening a chat on resume`() = runBlocking<Unit> {
        val inbox = newInbox()
        inbox.receive(bob) { alice }
        val offline = inbox.replay(alice, resolve = { ChatInviteDestination.TryAgain }, isCurrent = { true }, openChat = { false })

        assertEquals(ChatInviteReplay.TryAgain, offline)
        assertEquals(ChatInviteReplay.Skipped, assertNoPending(newInbox()))

        inbox.receive(bob) { alice }
        val retried = inbox.replay(alice, resolve = ::chatForBob, isCurrent = { true }, openChat = { true })
        assertEquals(ChatInviteReplay.Opened, retried)
    }

    @Test
    fun `a navigation that loses readiness can resume when the app is ready again`() = runBlocking<Unit> {
        val inbox = newInbox()
        inbox.receive(bob) { alice }
        val blockedNavigation = inbox.replay(alice, resolve = ::chatForBob, isCurrent = { true }, openChat = { false })
        val restored = newInbox().replay(alice, resolve = ::chatForBob, isCurrent = { true }, openChat = { true })

        assertEquals(ChatInviteReplay.Skipped, blockedNavigation)
        assertEquals(ChatInviteReplay.Opened, restored)
    }

    @Test
    fun `a terminal rejection clears only that pending invite`() = runBlocking<Unit> {
        val inbox = newInbox()
        inbox.receive(bob) { alice }

        val result = inbox.replay(alice, resolve = { ChatInviteDestination.Unavailable }, isCurrent = { true }, openChat = { false })

        assertEquals(ChatInviteReplay.Unavailable, result)
        assertEquals(ChatInviteReplay.Skipped, assertNoPending(newInbox()))
    }

    private fun newInbox(): ChatInviteInbox = ChatInviteInbox(ChatInviteStore(File(temporaryFolder.root, "pending")), Dispatchers.IO)

    private fun chatForBob(received: AccountId): ChatInviteDestination {
        assertEquals(bob, received)
        return ChatInviteDestination.Chat(bobChat)
    }

    private suspend fun assertNoPending(inbox: ChatInviteInbox, account: AccountId = alice): ChatInviteReplay = inbox.replay(
        account,
        resolve = { error("No invite should resolve for this account") },
        isCurrent = { true },
        openChat = { error("No chat should open") },
    )

    private fun account(byte: Byte): AccountId = ByteArray(32) { byte }.intoAccountId()
}
