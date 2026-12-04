package io.paritytech.polkadotapp.feature_chats_impl.domain.usecase

import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatRequest
import io.paritytech.polkadotapp.feature_chats_api.domain.model.Contact
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ContactWithChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatUserInputState
import io.paritytech.polkadotapp.test_shared.whenever
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito.mock

class BlockingInputStateTest {
    @Test
    fun `nothing blocks an established contact`() {
        assertNull(contactWithRequest().blockingInputState())
    }

    @Test
    fun `an outgoing chat request waits for approval`() {
        val state = contactWithRequest(pendingChatRequest = chatRequest(ChatRequest.Direction.OUTGOING)).blockingInputState()

        assertEquals(ChatUserInputState.WaitChatRequestApproval, state)
    }

    @Test
    fun `an incoming chat request has to be accepted`() {
        val state = contactWithRequest(pendingChatRequest = chatRequest(ChatRequest.Direction.INCOMING)).blockingInputState()

        assertEquals(ChatUserInputState.AcceptChatRequest, state)
    }

    @Test
    fun `a blocked contact has to be unblocked`() {
        assertEquals(ChatUserInputState.UnblockUser, contactWithRequest(isBlocked = true).blockingInputState())
    }

    @Test
    fun `a contact who left the chat blocks messaging`() {
        assertEquals(ChatUserInputState.PeerLeft, contactWithRequest(isPeerLeft = true).blockingInputState())
    }

    private fun chatRequest(direction: ChatRequest.Direction): ChatRequest {
        val request: ChatRequest = mock()
        whenever(request.direction).thenReturn(direction)
        whenever(request.status).thenReturn(ChatRequest.Status.PENDING)

        return request
    }

    private fun contactWithRequest(
        isBlocked: Boolean = false,
        isPeerLeft: Boolean = false,
        pendingChatRequest: ChatRequest? = null,
    ): ContactWithChatRequest {
        val contact: Contact = mock()
        whenever(contact.isBlocked).thenReturn(isBlocked)
        whenever(contact.isPeerLeft).thenReturn(isPeerLeft)

        return ContactWithChatRequest(contact = contact, pendingChatRequest = pendingChatRequest)
    }
}
