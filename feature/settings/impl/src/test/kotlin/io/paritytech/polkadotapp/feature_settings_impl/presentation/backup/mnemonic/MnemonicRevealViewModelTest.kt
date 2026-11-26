package io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic

import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModelEvent
import io.paritytech.polkadotapp.feature_settings_impl.SettingsRouter
import io.paritytech.polkadotapp.feature_settings_impl.domain.interactors.MnemonicRevealInteractor
import io.paritytech.polkadotapp.feature_settings_impl.presentation.backup.mnemonic.models.WrittenDownCheckUiState
import io.paritytech.polkadotapp.test_shared.thenSuspend
import io.paritytech.polkadotapp.test_shared.whenever
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify

class MnemonicRevealViewModelTest {
    private val router: SettingsRouter = mock(SettingsRouter::class.java)
    private val interactor: MnemonicRevealInteractor = mock(MnemonicRevealInteractor::class.java)
    private val needsPhraseConfirmation = MutableStateFlow(false)

    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = runBlocking<Unit> {
        Dispatchers.setMain(mainDispatcher)
        whenever(interactor.getMnemonic()).thenReturn(WORDS)
        whenever(interactor.observeNeedsPhraseConfirmation()).thenReturn(needsPhraseConfirmation)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `hides the checkbox when the phrase needs no confirmation`() = runTest(mainDispatcher) {
        needsPhraseConfirmation.value = false

        val viewModel = loadedViewModel()

        assertEquals(WrittenDownCheckUiState.Hidden, viewModel.writtenDownCheck.value)
    }

    @Test
    fun `shows an unticked checkbox while the phrase needs confirmation`() = runTest(mainDispatcher) {
        needsPhraseConfirmation.value = true

        val viewModel = loadedViewModel()

        assertEquals(WrittenDownCheckUiState.Unticked, viewModel.writtenDownCheck.value)
    }

    @Test
    fun `ticks the checkbox once the confirmation is recorded`() = runTest(mainDispatcher) {
        needsPhraseConfirmation.value = true
        val viewModel = loadedViewModel()

        needsPhraseConfirmation.value = false
        advanceUntilIdle()

        assertEquals(WrittenDownCheckUiState.Ticked, viewModel.writtenDownCheck.value)
    }

    @Test
    fun `ticking confirms the phrase once on a double tap`() = runTest(mainDispatcher) {
        needsPhraseConfirmation.value = true
        val confirmation = withPendingConfirmation()
        val viewModel = loadedViewModel()

        viewModel.onWrittenDownTicked()
        viewModel.onWrittenDownTicked()
        advanceUntilIdle()
        confirmation.complete(Result.success(Unit))
        advanceUntilIdle()

        verifyPhraseConfirmed(times = 1)
    }

    @Test
    fun `ticking does nothing when the checkbox is hidden`() = runTest(mainDispatcher) {
        needsPhraseConfirmation.value = false
        val viewModel = loadedViewModel()

        viewModel.onWrittenDownTicked()
        advanceUntilIdle()

        verifyPhraseConfirmed(times = 0)
    }

    @Test
    fun `a failed confirmation shows an error and keeps the checkbox unticked`() = runTest(mainDispatcher) {
        needsPhraseConfirmation.value = true
        withConfirmationResult(Result.failure(IllegalStateException("preferences unavailable")))
        val viewModel = loadedViewModel()
        val events = collectEvents(viewModel)

        viewModel.onWrittenDownTicked()
        advanceUntilIdle()

        assertSinglePresentationError(events)
        assertEquals(WrittenDownCheckUiState.Unticked, viewModel.writtenDownCheck.value)
    }

    @Test
    fun `ticking again after a failed confirmation retries it`() = runTest(mainDispatcher) {
        needsPhraseConfirmation.value = true
        withConfirmationResult(Result.failure(IllegalStateException("preferences unavailable")))
        val viewModel = loadedViewModel()

        viewModel.onWrittenDownTicked()
        advanceUntilIdle()
        viewModel.onWrittenDownTicked()
        advanceUntilIdle()

        verifyPhraseConfirmed(times = 2)
    }

    private fun TestScope.loadedViewModel(): MnemonicRevealViewModel {
        val viewModel = MnemonicRevealViewModel(router, interactor)
        advanceUntilIdle()
        return viewModel
    }

    private fun assertSinglePresentationError(events: List<BaseViewModelEvent>) {
        val isPresentationError = events.singleOrNull() is BaseViewModelEvent.PresentationError
        assertTrue("Expected one presentation error, got $events", isPresentationError)
    }

    private fun TestScope.collectEvents(viewModel: MnemonicRevealViewModel): List<BaseViewModelEvent> {
        val events = mutableListOf<BaseViewModelEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.toList(events) }
        return events
    }

    private suspend fun withConfirmationResult(result: Result<Unit>) {
        whenever(interactor.confirmPhraseWrittenDown()).thenReturn(result)
    }

    private suspend fun withPendingConfirmation(): CompletableDeferred<Result<Unit>> {
        val confirmation = CompletableDeferred<Result<Unit>>()
        whenever(interactor.confirmPhraseWrittenDown()).thenSuspend { confirmation.await() }
        return confirmation
    }

    private suspend fun verifyPhraseConfirmed(times: Int) {
        verify(interactor, times(times)).confirmPhraseWrittenDown()
    }

    private companion object {
        val WORDS = List(12) { "word$it" }
    }
}
