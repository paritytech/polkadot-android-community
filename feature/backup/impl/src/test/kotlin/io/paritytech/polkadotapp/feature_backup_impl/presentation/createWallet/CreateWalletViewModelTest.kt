package io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.paritytech.polkadotapp.feature_backup_api.presentation.CreateWalletPayload
import io.paritytech.polkadotapp.feature_backup_impl.BackupRouter
import io.paritytech.polkadotapp.feature_backup_impl.domain.createWallet.CreateWalletInteractor
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.CreateWalletUiState
import io.paritytech.polkadotapp.feature_backup_impl.presentation.createWallet.model.PasskeyFailedAction
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.io.IOException

class CreateWalletViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val router = mockk<BackupRouter>(relaxed = true)
    private val interactor = mockk<CreateWalletInteractor>()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a double tap on Create passkey creates the wallet once`() = runTest(mainDispatcher) {
        withScreenLock(isSet = true)
        withPasskeyWalletResult(Result.success(Unit))
        val viewModel = CreateWalletViewModel(interactor, router)

        viewModel.onCreatePasskey()
        viewModel.onCreatePasskey()
        advanceUntilIdle()

        coVerify(exactly = 1) { interactor.createPasskeyWallet() }
    }

    @Test
    fun `a created passkey wallet finishes with CREATED`() = runTest(mainDispatcher) {
        withScreenLock(isSet = true)
        withPasskeyWalletResult(Result.success(Unit))
        val viewModel = CreateWalletViewModel(interactor, router)

        viewModel.onCreatePasskey()
        advanceUntilIdle()

        verifyFinishedWithCreated()
    }

    @Test
    fun `no screen lock stops before the passkey sheet and offers its settings`() = runTest(mainDispatcher) {
        withScreenLock(isSet = false)
        val viewModel = CreateWalletViewModel(interactor, router)

        viewModel.onCreatePasskey()
        advanceUntilIdle()
        viewModel.onOpenScreenLockSettings()

        assertEquals(PasskeyFailedAction.SET_SCREEN_LOCK, mainActionOf(viewModel))
        verify { router.openScreenLockSettings() }
        coVerify(exactly = 0) { interactor.createPasskeyWallet() }
    }

    @Test
    fun `no screen lock never shows the passkey as being created`() = runTest(mainDispatcher) {
        withScreenLock(isSet = false)
        val viewModel = CreateWalletViewModel(interactor, router)
        val shownStates = collectStates(viewModel)

        viewModel.onCreatePasskey()
        advanceUntilIdle()

        val creating = CreateWalletUiState.Intro(isCreating = true)
        assertFalse("Expected no creating state, got $shownStates", creating in shownStates)
    }

    @Test
    fun `resuming with a screen lock now set starts creation`() = runTest(mainDispatcher) {
        withScreenLock(isSet = false)
        withPasskeyWalletResult(Result.success(Unit))
        val viewModel = CreateWalletViewModel(interactor, router)
        viewModel.onCreatePasskey()
        advanceUntilIdle()

        withScreenLock(isSet = true)
        viewModel.onScreenResumed()
        advanceUntilIdle()

        coVerify(exactly = 1) { interactor.createPasskeyWallet() }
        verifyFinishedWithCreated()
    }

    @Test
    fun `resuming still without a screen lock does nothing`() = runTest(mainDispatcher) {
        withScreenLock(isSet = false)
        val viewModel = CreateWalletViewModel(interactor, router)
        viewModel.onCreatePasskey()
        advanceUntilIdle()

        viewModel.onScreenResumed()
        advanceUntilIdle()

        assertEquals(PasskeyFailedAction.SET_SCREEN_LOCK, mainActionOf(viewModel))
        coVerify(exactly = 0) { interactor.createPasskeyWallet() }
    }

    @Test
    fun `a cancelled passkey sheet offers Try again`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Cancelled)

        assertEquals(PasskeyFailedAction.TRY_AGAIN, mainActionOf(viewModel))
    }

    @Test
    fun `a transient passkey failure offers Try again`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Transient(IOException("timeout")))

        assertEquals(PasskeyFailedAction.TRY_AGAIN, mainActionOf(viewModel))
    }

    @Test
    fun `unavailable passkeys offer only Continue with a recovery phrase`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Unavailable(null))

        assertEquals(PasskeyFailedAction.CONTINUE_WITH_PHRASE, mainActionOf(viewModel))
    }

    @Test
    fun `Try again after a failure creates the wallet again`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Cancelled)

        viewModel.onCreatePasskey()
        advanceUntilIdle()

        coVerify(exactly = 2) { interactor.createPasskeyWallet() }
    }

    @Test
    fun `Try again is ignored when the passkeys are unavailable`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Unavailable(null))

        viewModel.onCreatePasskey()
        advanceUntilIdle()

        coVerify(exactly = 1) { interactor.createPasskeyWallet() }
    }

    @Test
    fun `Continue with a recovery phrase opens Write down phrase and keeps the failure`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Cancelled)

        viewModel.onUsePhrase()
        advanceUntilIdle()

        verify { router.openWriteDownPhrase() }
        assertEquals(PasskeyFailedAction.TRY_AGAIN, mainActionOf(viewModel))
    }

    @Test
    fun `a CREATED result from the phrase screen finishes with CREATED`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Unavailable(null))

        viewModel.onWalletCreatedWithPhrase()

        verifyFinishedWithCreated()
    }

    @Test
    fun `back closes the screen with no result`() = runTest(mainDispatcher) {
        val viewModel = failedViewModel(PasskeyError.Cancelled)

        viewModel.onBackClick()

        verify { router.back() }
        verify(exactly = 0) { router.backWithResult<Any>(any(), any()) }
    }

    @Test
    fun `back is ignored while the passkey is being created`() = runTest(mainDispatcher) {
        withScreenLock(isSet = true)
        val pendingCreation = CompletableDeferred<Result<Unit>>()
        coEvery { interactor.createPasskeyWallet() } coAnswers { pendingCreation.await() }
        val viewModel = CreateWalletViewModel(interactor, router)
        viewModel.onCreatePasskey()
        advanceUntilIdle()

        viewModel.onBackClick()
        pendingCreation.complete(Result.success(Unit))
        advanceUntilIdle()

        verify(exactly = 0) { router.back() }
    }

    private fun TestScope.failedViewModel(error: Throwable): CreateWalletViewModel {
        withScreenLock(isSet = true)
        withPasskeyWalletResult(Result.failure(error))
        val viewModel = CreateWalletViewModel(interactor, router)
        viewModel.onCreatePasskey()
        advanceUntilIdle()
        return viewModel
    }

    private fun TestScope.collectStates(viewModel: CreateWalletViewModel): List<CreateWalletUiState> {
        val states = mutableListOf<CreateWalletUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.toList(states) }
        return states
    }

    private fun withScreenLock(isSet: Boolean) {
        every { interactor.isScreenLockSet() } returns isSet
    }

    private fun withPasskeyWalletResult(result: Result<Unit>) {
        coEvery { interactor.createPasskeyWallet() } returns result
    }

    private fun mainActionOf(viewModel: CreateWalletViewModel): PasskeyFailedAction? {
        val failed = viewModel.state.value as? CreateWalletUiState.PasskeyFailed
        return failed?.mainAction
    }

    private fun verifyFinishedWithCreated() {
        verify { router.backWithResult(CreateWalletPayload.REQUEST_KEY, CreateWalletPayload.Result.CREATED) }
    }
}
