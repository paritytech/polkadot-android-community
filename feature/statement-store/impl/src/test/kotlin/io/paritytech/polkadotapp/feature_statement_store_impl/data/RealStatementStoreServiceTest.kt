package io.paritytech.polkadotapp.feature_statement_store_impl.data

import com.google.gson.Gson
import io.novasama.substrate_sdk_android.wsrpc.SocketService
import io.novasama.substrate_sdk_android.wsrpc.request.runtime.RuntimeRequest
import io.novasama.substrate_sdk_android.wsrpc.subscription.response.SubscriptionChange
import io.paritytech.polkadotapp.chains.multiNetwork.ChainRegistry
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.multiNetwork.connection.ChainConnection
import io.paritytech.polkadotapp.feature_statement_store_api.data.TopicFilter
import io.paritytech.polkadotapp.feature_statement_store_api.domain.models.StatementStoreActivity
import io.paritytech.polkadotapp.test_shared.any
import io.paritytech.polkadotapp.test_shared.whenever
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock

class RealStatementStoreServiceTest {
    private val chainRegistry: ChainRegistry = mock(ChainRegistry::class.java)
    private val connection: ChainConnection = mock(ChainConnection::class.java)
    private val socketService: SocketService = mock(SocketService::class.java)
    private val peer = RealStatementStorePeer(
        KnownChains(people = PEOPLE, assetHub = "hub", bulletIn = "bulletin", hydration = null),
    )
    private val service = RealStatementStoreService(chainRegistry, peer, Gson())

    @Before
    fun setUp() = runBlocking<Unit> {
        whenever(chainRegistry.getConnection(PEOPLE)).thenReturn(connection)
        whenever(connection.socketService).thenReturn(socketService)
    }

    @Test
    fun `leaves the peer idle when a statement subscription is opened directly`() = runBlocking<Unit> {
        withPeerSending(emptyPage())

        collecting {
            assertEquals(StatementStoreActivity.Idle, peer.observeActivity().first())
        }
    }

    private fun withPeerSending(change: SubscriptionChange) {
        whenever(socketService.subscribe(any<RuntimeRequest>(), any(), any())).thenAnswer { invocation ->
            val listener = invocation.getArgument<SocketService.ResponseListener<SubscriptionChange>>(1)
            listener.onNext(change)
            mock(SocketService.Cancellable::class.java)
        }
    }

    private suspend fun collecting(assertions: suspend () -> Unit) = coroutineScope {
        val firstPage = CompletableDeferred<Unit>()
        val collection: Job = launch { service.subscribeStatements(FILTER).collect { firstPage.complete(Unit) } }
        firstPage.await()

        try {
            assertions()
        } finally {
            collection.cancelAndJoin()
        }
    }

    private fun emptyPage() = SubscriptionChange(
        jsonrpc = "2.0",
        method = "statement_subscribeStatement",
        params = SubscriptionChange.Params(
            result = mapOf("event" to "statements", "data" to mapOf("statements" to emptyList<String>(), "remaining" to 0)),
            subscription = "sub-1",
        ),
    )

    private companion object {
        const val PEOPLE = "people"
        val FILTER = TopicFilter.MatchAll(listOf("topic".toByteArray()))
    }
}
