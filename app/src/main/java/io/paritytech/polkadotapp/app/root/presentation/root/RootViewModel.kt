package io.paritytech.polkadotapp.app.root.presentation.root

import android.net.Uri
import androidx.lifecycle.viewModelScope
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.app.root.domain.RootInteractor
import io.paritytech.polkadotapp.app.root.domain.invite.ChatInviteDestination
import io.paritytech.polkadotapp.app.root.domain.invite.ChatInviteInbox
import io.paritytech.polkadotapp.app.root.domain.invite.ChatInviteReplay
import io.paritytech.polkadotapp.app.root.domain.invite.DeferredChatInvite
import io.paritytech.polkadotapp.app.root.presentation.main.BottomNavHeightProvider
import io.paritytech.polkadotapp.common.data.memory.ComputationalScope
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.deeplink.DeepLinkHandler
import io.paritytech.polkadotapp.common.presentation.deeplink.DeeplinkProcessingOutcome
import io.paritytech.polkadotapp.common.presentation.deeplink.flatten
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.FeatureOption
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.disable
import io.paritytech.polkadotapp.common.utils.enable
import io.paritytech.polkadotapp.common.utils.isEnabled
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.common.utils.shareInBackground
import io.paritytech.polkadotapp.common.utils.stateInBackground
import io.paritytech.polkadotapp.design.theme.AppThemeSelector
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_account_api.domain.model.MetaAccount
import io.paritytech.polkadotapp.feature_chats_api.domain.chatRequest.ChatRequestServiceCoordinator
import io.paritytech.polkadotapp.feature_chats_api.domain.error.StartChatError
import io.paritytech.polkadotapp.feature_chats_api.domain.middleware.bot.ChatBotStateController
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.ChatFeedPayload
import io.paritytech.polkadotapp.feature_chats_impl.domain.ChatEngine
import io.paritytech.polkadotapp.feature_chats_impl.domain.error.MediaShareError
import io.paritytech.polkadotapp.feature_chats_impl.domain.error.asMediaShareError
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteIntake
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteLink
import io.paritytech.polkadotapp.feature_chats_impl.domain.usecase.StartChatDataUseCase
import io.paritytech.polkadotapp.feature_chats_impl.presentation.error.toPresentationError
import io.paritytech.polkadotapp.feature_chats_impl.presentation.search.models.toChatFeedPayload
import io.paritytech.polkadotapp.feature_chats_impl.presentation.shareToChat.ShareToChatPayload
import io.paritytech.polkadotapp.feature_chats_impl.share.MediaShareHandler
import io.paritytech.polkadotapp.feature_coinage_api.domain.externalPayment.ExternalPaymentWorkerStarter
import io.paritytech.polkadotapp.feature_coinage_api.domain.service.CoinageServiceStarter
import io.paritytech.polkadotapp.feature_connection_status_api.presentation.mixin.ChainHealthMixin
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.ActiveInstallationState
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.ActiveInstallationStateProvider
import io.paritytech.polkadotapp.feature_device_sync_api.domain.activeInstallation.runWhileThisInstallation
import io.paritytech.polkadotapp.feature_device_sync_api.domain.transfer.DeviceTransferRequestListener
import io.paritytech.polkadotapp.feature_device_sync_api.presentation.DeviceTransferRequestPayload
import io.paritytech.polkadotapp.feature_fund_api.domain.AutoConvertDepositService
import io.paritytech.polkadotapp.feature_products_impl.domain.exploreProducts.ExploreProductsService
import io.paritytech.polkadotapp.feature_products_impl.domain.funding.FundingProductsWarmUp
import io.paritytech.polkadotapp.feature_settings_impl.domain.interactors.SyncPriceCurrencyChange
import io.paritytech.polkadotapp.feature_splash_api.presentation.SplashPassedObserver
import io.paritytech.polkadotapp.feature_sso_impl.domain.SsoService
import io.paritytech.polkadotapp.feature_statement_store_api.domain.slotAllocator.StatementStoreSlotAllocator
import io.paritytech.polkadotapp.feature_usernames_api.domain.usecase.ObserveAccountOnboardingStatusUseCase
import io.paritytech.polkadotapp.tools_jwt_auth_impl.domain.warmUp.JwtAuthWarmUpService
import io.paritytech.polkadotapp.tools_remoteconfig_api.RemoteConfigService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import timber.log.Timber
import java.util.Optional
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

@HiltViewModel
class RootViewModel @Inject internal constructor(
    private val rootInteractor: RootInteractor,
    private val syncPriceCurrencyChange: SyncPriceCurrencyChange,
    private val deeplinkHandler: DeepLinkHandler,
    private val splashPassedObserver: SplashPassedObserver,
    private val remoteConfigService: RemoteConfigService,
    private val depositService: AutoConvertDepositService,
    private val coinageServiceStarter: CoinageServiceStarter,
    private val externalPaymentWorkerStarter: ExternalPaymentWorkerStarter,
    private val statementStoreSlotAllocator: StatementStoreSlotAllocator,
    private val ssoService: SsoService,
    private val chatRequestServiceCoordinator: ChatRequestServiceCoordinator,
    private val exploreProductsService: ExploreProductsService,
    private val fundingProductsWarmUp: FundingProductsWarmUp,
    private val jwtAuthWarmUpService: JwtAuthWarmUpService,
    private val activeInstallationStateProvider: ActiveInstallationStateProvider,
    private val deviceTransferRequestListener: DeviceTransferRequestListener,
    private val rootRouter: RootRouter,
    private val chatBotStateController: ChatBotStateController,
    private val mediaShareHandler: MediaShareHandler,
    private val chatInviteLink: ChatInviteLink,
    private val chatInviteInbox: Lazy<ChatInviteInbox>,
    private val deferredChatInvite: Optional<Lazy<DeferredChatInvite>>,
    private val startChatData: Lazy<StartChatDataUseCase>,
    private val accountRepository: AccountRepository,
    appThemeSelector: AppThemeSelector,
    chatEngine: ChatEngine,
    observeAccountOnboardingStatus: ObserveAccountOnboardingStatusUseCase,
    bottomNavHeightProvider: BottomNavHeightProvider,
    chainHealthMixinFactory: ChainHealthMixin.Factory,
    coroutineDispatchers: CoroutineDispatchers,
) : BaseViewModel(), RootContract {
    override val chatOverlays = chatEngine.observeActiveOverlays()
    override val isOnboarded = observeAccountOnboardingStatus().map { it.isOnboarded }
    override val bottomNavHeight = bottomNavHeightProvider.heightDp
    val appTheme = appThemeSelector.selectedTheme
    override val chainsHealth = chainHealthMixinFactory.create(this).model

    private val networkStatusTooltipDismissed = MutableStateFlow(!rootInteractor.shouldShowNetworkStatusTooltip())
    private val chainRingsOnScreen = chainsHealth.map { it.rows.isNotEmpty() }

    override val isNetworkStatusTooltipVisible = combine(
        networkStatusTooltipDismissed,
        isOnboarded,
        chainRingsOnScreen,
    ) { dismissed, onboarded, ringsOnScreen ->
        !dismissed && onboarded && ringsOnScreen
    }.stateInBackground(initialValue = false)

    private val paymentsSetupNoticeDismissed = MutableStateFlow(false)

    // Registration starts only after onboarding, so a wait before it is not a delayed backup.
    override val isPaymentsSetupNoticeVisible = combine(
        rootInteractor.observePaymentsSetupPending(),
        isOnboarded,
        paymentsSetupNoticeDismissed,
    ) { pending, onboarded, dismissed ->
        pending && onboarded && !dismissed
    }.stateInBackground(initialValue = false)

    private val servicesScope = ComputationalScope(viewModelScope + coroutineDispatchers.computation)

    init {
        with(servicesScope) {
            launch {
                activeInstallationStateProvider.runWhileThisInstallation { startActiveInstallationServices() }
            }

            launch {
                remoteConfigService.sync()
                    .onSuccess { launchServicesBasedOnRemoteConfig() }
            }

            launch { jwtAuthWarmUpService.warmUpToken() }
            launch { rootInteractor.printAccountAddresses() }
            launch { checkDevReset() }
        }
        watchSsoEvents(servicesScope)
        launch { leaveWhenThisPhoneIsReplaced() }
        launch { openTransferRequests() }
    }

    private suspend fun leaveWhenThisPhoneIsReplaced() {
        var wasActive = false
        activeInstallationStateProvider.observeState().collect { state ->
            if (wasActive && state == ActiveInstallationState.NOT_THIS_INSTALLATION) rootRouter.openDeviceTransferReceiver()
            wasActive = state == ActiveInstallationState.THIS_INSTALLATION ||
                state == ActiveInstallationState.HANDING_OVER_TO_ANOTHER_INSTALLATION
        }
    }

    private suspend fun openTransferRequests() {
        combine(isOnboarded, deviceTransferRequestListener.observePendingRequest()) { isOnboarded, request ->
            request?.takeIf { isOnboarded }
        }
            .distinctUntilChangedBy { it?.requestId }
            .filterNotNull()
            .collect { request ->
                rootRouter.openDeviceTransferRequest(
                    DeviceTransferRequestPayload(
                        requestId = request.requestId,
                        deviceModel = request.deviceModel,
                        operatingSystem = request.operatingSystem,
                        createdAt = request.createdAt,
                    ),
                )
            }
    }

    private fun CoroutineScope.startActiveInstallationServices() {
        with(ComputationalScope(this)) {
            // Durability must not hang off the remote config fetch: a failed sync would otherwise skip
            // handoff release and transaction recovery for the whole session.
            coinageServiceStarter.start()
            externalPaymentWorkerStarter.start()

            launch { chatRequestServiceCoordinator.runChatRequestServices() }
            launch { chatBotStateController.activateDefaultBots() }
        }
    }

    private fun launchServicesBasedOnRemoteConfig() {
        with(servicesScope) {
            launch { rootInteractor.syncPrices() }
            launch {
                activeInstallationStateProvider.runWhileThisInstallation {
                    with(ComputationalScope(this)) { depositService.startObserveAndConvert() }
                    statementStoreSlotAllocator.scheduleSlotRenewals()
                }
            }
            launch { syncPriceCurrencyChange.startObserving() }

            rootInteractor.startUpdateSystems().shareInBackground()
        }
        warmUpWebProducts(servicesScope)
    }

    private fun warmUpWebProducts(scope: ComputationalScope) {
        if (FeatureOption.BROWSE_TAB.isEnabled) {
            scope.launch { exploreProductsService.warmUpExploreLoading() }
        }
        scope.launch { fundingProductsWarmUp.warmUp() }
    }

    override val showDevResetPrompt = MutableStateFlow(false)

    override fun onDevResetStartOverClick() {
        launch { rootInteractor.clearAllAndClose() }
    }

    override fun onDevResetDismissClick() {
        showDevResetPrompt.disable()
    }

    override fun dismissNetworkStatusTooltip() {
        if (networkStatusTooltipDismissed.value) return
        networkStatusTooltipDismissed.value = true
        rootInteractor.markNetworkStatusTooltipShown()
    }

    override fun dismissPaymentsSetupNotice() {
        paymentsSetupNoticeDismissed.value = true
    }

    private suspend fun checkDevReset() {
        if (rootInteractor.isDevResetNeeded()) {
            showDevResetPrompt.enable()
        }
    }

    private val _showDeeplinkOutcome = OneShotEventChannel<DeeplinkProcessingOutcome>()
    val showDeeplinkOutcome = _showDeeplinkOutcome.receiveAsFlow()

    fun onRestoredPastSplash() {
        splashPassedObserver.setSplashPassed()
    }

    fun handleDeepLink(uri: Uri) = launch {
        splashPassedObserver.awaitSplashPassed()
        val outcome = deeplinkHandler.handle(uri)
            .onFailure { Timber.e(it, "Failed to handle deeplink") }
            .flatten()
        _showDeeplinkOutcome.trySend(outcome)
    }

    fun handleMediaShare(payload: ShareToChatPayload) = launch {
        splashPassedObserver.awaitSplashPassed()

        val result = if (isOnboarded.first()) {
            mediaShareHandler.handle(payload)
        } else {
            Result.failure(MediaShareError.NoAccount)
        }

        result.onFailure { showPresentationError(it.asMediaShareError().toPresentationError()) }
    }

    internal fun handleChatInviteLink(uri: Uri, explicitTap: Boolean): Boolean {
        when (val intake = chatInviteLink.parse(uri.toString(), uri.host)) {
            ChatInviteIntake.Unrelated -> return false
            ChatInviteIntake.Malformed -> if (explicitTap) showMessage(RCommon.string.chat_invite_open_unavailable)
            is ChatInviteIntake.Received -> if (explicitTap) {
                launch {
                    runCancellableCatching {
                        chatInviteInbox.get().receive(intake.peerAccountId, ::currentInviteAccount)
                    }.onFailure { showMessage(RCommon.string.chat_invite_open_unavailable) }
                }
            }
        }
        return true
    }

    internal fun recoverInstalledChatInvite() {
        val deferred = deferredChatInvite.orElse(null) ?: return
        launch {
            runCancellableCatching {
                deferred.get().recover(::currentInviteAccount)
            }.onFailure { Timber.w("Could not recover chat invite after install") }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    internal suspend fun replayChatInvites(mainGraphActive: Flow<Boolean>, openChat: (ChatFeedPayload) -> Boolean) {
        if (!chatInviteLink.enabled) return

        val activeAccount = isOnboarded.distinctUntilChanged().flatMapLatest { onboarded ->
            if (onboarded) accountRepository.walletAccountFlow().map(MetaAccount::defaultAccountId) else flowOf(null)
        }.distinctUntilChanged()

        val inbox = chatInviteInbox.get()
        inbox.readyToReplay(mainGraphActive, activeAccount).collectLatest { account ->
            if (account == null) return@collectLatest
            val outcome = runCancellableCatching {
                inbox.replay(
                    account = account,
                    resolve = { resolveInvite(it, account) },
                    isCurrent = { currentInviteAccount() == account },
                    openChat = openChat,
                )
            }.getOrElse { ChatInviteReplay.TryAgain }
            when (outcome) {
                ChatInviteReplay.Skipped, ChatInviteReplay.Opened -> Unit
                ChatInviteReplay.Unavailable -> showMessage(RCommon.string.chat_invite_open_unavailable)
                ChatInviteReplay.TryAgain -> showMessage(RCommon.string.chat_invite_open_retry)
            }
        }
    }

    private suspend fun currentInviteAccount(): AccountId? =
        if (accountRepository.areAccountsInitialized()) accountRepository.getWalletAccount().defaultAccountId() else null

    private suspend fun resolveInvite(peer: AccountId, account: AccountId): ChatInviteDestination {
        val data = startChatData.get().forInvite(peer, account).getOrElse {
            return if (it == StartChatError.PeerNotRegistered) ChatInviteDestination.Unavailable else ChatInviteDestination.TryAgain
        } ?: return ChatInviteDestination.Unavailable
        return ChatInviteDestination.Chat(data.toChatFeedPayload())
    }

    private fun watchSsoEvents(scope: CoroutineScope) {
        if (FeatureOption.LINKED_DEVICES.isEnabled) {
            ssoService.watchSsoEvents().launchIn(scope)
        }
    }
}
