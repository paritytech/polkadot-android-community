package io.paritytech.polkadotapp.feature_backup_impl.presentation.writeDownPhrase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.novasama.substrate_sdk_android.encrypt.mnemonic.Mnemonic
import io.novasama.substrate_sdk_android.encrypt.mnemonic.MnemonicCreator
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModelEvent
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletPayload
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletResult
import io.paritytech.polkadotapp.feature_backup_impl.BackupRouter
import io.paritytech.polkadotapp.feature_backup_impl.domain.writeDownPhrase.WriteDownPhraseInteractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WriteDownPhraseViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val mnemonic: Mnemonic = MnemonicCreator.randomMnemonic(Mnemonic.Length.TWELVE)
    private val router = mockk<BackupRouter>(relaxed = true)
    private val interactor = mockk<WriteDownPhraseInteractor> {
        every { generatePhrase() } returns mnemonic
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `shows the generated phrase with Continue disabled`() = runTest(mainDispatcher) {
        val viewModel = WriteDownPhraseViewModel(interactor, router)

        val shownWords = viewModel.state.value.words.map { it.value }

        assertEquals(mnemonic.wordList, shownWords)
        assertEquals(false, viewModel.state.value.isContinueEnabled)
    }

    @Test
    fun `Continue does nothing until the phrase is ticked as written down`() = runTest(mainDispatcher) {
        val viewModel = WriteDownPhraseViewModel(interactor, router)

        viewModel.onContinue()
        advanceUntilIdle()

        coVerify(exactly = 0) { interactor.createPhraseWallet(any()) }
    }

    @Test
    fun `ticking the phrase enables Continue`() = runTest(mainDispatcher) {
        val viewModel = WriteDownPhraseViewModel(interactor, router)

        viewModel.onConfirmedChange(true)
        advanceUntilIdle()

        assertEquals(true, viewModel.state.value.isContinueEnabled)
    }

    @Test
    fun `a double tap on Continue saves the wallet once`() = runTest(mainDispatcher) {
        withSaveResult(Result.success(Unit))
        val viewModel = confirmedViewModel()

        viewModel.onContinue()
        viewModel.onContinue()
        advanceUntilIdle()

        coVerify(exactly = 1) { interactor.createPhraseWallet(mnemonic) }
    }

    @Test
    fun `a saved phrase wallet returns CREATED`() = runTest(mainDispatcher) {
        withSaveResult(Result.success(Unit))
        val viewModel = confirmedViewModel()

        viewModel.onContinue()
        advanceUntilIdle()

        verify { router.backWithResult(CreateWalletPayload.REQUEST_KEY, CreateWalletResult.CREATED) }
    }

    @Test
    fun `a failed save returns to the ticked phrase with an error`() = runTest(mainDispatcher) {
        withSaveResult(Result.failure(IllegalStateException("database locked")))
        val viewModel = confirmedViewModel()

        viewModel.onContinue()
        advanceUntilIdle()

        val event = viewModel.events.first()
        assertTrue("Expected a presentation error, got $event", event is BaseViewModelEvent.PresentationError)
        assertEquals(false, viewModel.state.value.isSaving)
        assertEquals(true, viewModel.state.value.isContinueEnabled)
        verify(exactly = 0) { router.backWithResult<Any>(any(), any()) }
    }

    @Test
    fun `back closes the screen with no result`() = runTest(mainDispatcher) {
        val viewModel = WriteDownPhraseViewModel(interactor, router)

        viewModel.onBackClick()

        verify { router.back() }
        verify(exactly = 0) { router.backWithResult<Any>(any(), any()) }
    }

    private fun confirmedViewModel(): WriteDownPhraseViewModel {
        val viewModel = WriteDownPhraseViewModel(interactor, router)
        viewModel.onConfirmedChange(true)
        return viewModel
    }

    private fun withSaveResult(result: Result<Unit>) {
        coEvery { interactor.createPhraseWallet(mnemonic) } returns result
    }
}
