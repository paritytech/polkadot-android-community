package io.paritytech.polkadotapp.app.root.presentation.root

import android.content.Intent
import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import dagger.hilt.android.AndroidEntryPoint
import io.paritytech.polkadotapp.app.BuildConfig
import io.paritytech.polkadotapp.app.R
import io.paritytech.polkadotapp.app.root.navigation.NavigationHolder
import io.paritytech.polkadotapp.app.root.navigation.chats.ChatsNavigator
import io.paritytech.polkadotapp.app.root.navigation.chats.hasMainGraph
import io.paritytech.polkadotapp.app.root.presentation.root.compose.DevResetOverlay
import io.paritytech.polkadotapp.app.root.presentation.root.compose.PaymentsSetupNotice
import io.paritytech.polkadotapp.app.root.presentation.root.compose.RootNavBarHost
import io.paritytech.polkadotapp.app.root.presentation.root.compose.chatoverlay.ChatExtensionOverlayHost
import io.paritytech.polkadotapp.common.presentation.deeplink.DeeplinkProcessingOutcome
import io.paritytech.polkadotapp.common.presentation.formatters.time.LocalTimeFormatter
import io.paritytech.polkadotapp.common.presentation.formatters.time.TimeFormatter
import io.paritytech.polkadotapp.common.presentation.notification.AppNotificationHost
import io.paritytech.polkadotapp.common.presentation.notification.AppNotifier
import io.paritytech.polkadotapp.common.presentation.notification.error
import io.paritytech.polkadotapp.common.presentation.paymentAsset.LocalPaymentAssetBrand
import io.paritytech.polkadotapp.common.presentation.paymentAsset.PaymentAssetBrandProvider
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.presentation.screens.ObserveViewModelEvents
import io.paritytech.polkadotapp.common.utils.observe
import io.paritytech.polkadotapp.common.utils.observeWhenCreated
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.designsystem.themes.PolkadotAppTheme
import io.paritytech.polkadotapp.feature_chats_impl.share.MediaShareReader
import io.paritytech.polkadotapp.feature_connection_status_api.presentation.ChainHealthBar
import io.paritytech.polkadotapp.feature_connection_status_api.presentation.ChainHealthBarDefaults
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt
import io.paritytech.polkadotapp.common.R as RCommon

@AndroidEntryPoint
class RootActivity : AppCompatActivity(R.layout.activity_root) {
    @Inject
    lateinit var navigationHolder: NavigationHolder

    @Inject
    lateinit var contextManager: ContextManager

    @Inject
    lateinit var timeFormatter: TimeFormatter

    @Inject
    lateinit var appNotifier: AppNotifier

    @Inject
    lateinit var paymentAssetBrandProvider: PaymentAssetBrandProvider

    @Inject
    lateinit var mediaShareReader: MediaShareReader

    @Inject
    lateinit var chatsNavigator: ChatsNavigator

    private val viewModel by viewModels<RootViewModel>()

    private val navHostFragment: NavHostFragment by lazy(LazyThreadSafetyMode.NONE) {
        supportFragmentManager.findFragmentById(R.id.rootNavHost) as NavHostFragment
    }

    private val navController: NavController by lazy(LazyThreadSafetyMode.NONE) {
        navHostFragment.navController
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        super.onCreate(savedInstanceState)

        navigationHolder.attach(navController)
        contextManager.attachActivity(this)

        // Splash takes itself off the back stack, so a restored process never runs it again to report that it passed.
        if (savedInstanceState != null && navController.currentDestination?.id != R.id.splashFragment) {
            viewModel.onRestoredPastSplash()
        }

        intent?.let { processIntent(it, isRestored = savedInstanceState != null) }

        handleDeeplinkOutcome()
        if (BuildConfig.CHAT_INVITE_HOST.isNotEmpty()) {
            viewModel.recoverInstalledChatInvite()
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    val mainGraphActive = navController.currentBackStackEntryFlow
                        .map { navController.hasMainGraph() }
                        .distinctUntilChanged()
                    viewModel.replayChatInvites(mainGraphActive) { payload ->
                        !supportFragmentManager.isStateSaved && chatsNavigator.openInviteChatFeed(payload)
                    }
                }
            }
        }
        syncSplashScreenTheme()
        if (BuildConfig.DEBUG) {
            setupDevResetOverlay()
        }
        setupRootNavBar()
        setupAppNotificationOverlay()

        setupChatExtensionOverlay()
        setupPaymentsSetupNotice()
        setupChainHealthBar()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        processIntent(intent, isRestored = false)
    }

    override fun onDestroy() {
        super.onDestroy()

        contextManager.detachActivity()
        navigationHolder.detach()
    }

    private fun syncSplashScreenTheme() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

        viewModel.appTheme.observeWhenCreated { theme ->
            splashScreen.setSplashScreenTheme(theme.splashScreenTheme)
        }
    }

    private fun handleDeeplinkOutcome() {
        viewModel.showDeeplinkOutcome.observe { deeplinkProcessingOutcome ->
            when (deeplinkProcessingOutcome) {
                DeeplinkProcessingOutcome.NoOp -> {}

                is DeeplinkProcessingOutcome.ShowMessage -> appNotifier.error(
                    deeplinkProcessingOutcome.message
                )

                is DeeplinkProcessingOutcome.Navigate -> deeplinkProcessingOutcome.navigate()
            }
        }
    }

    private fun setupDevResetOverlay() {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val showPrompt by viewModel.showDevResetPrompt.collectAsStateWithLifecycle()
                DevResetOverlay(
                    isVisible = showPrompt,
                    onStartOverClick = viewModel::onDevResetStartOverClick,
                    onDismissClick = viewModel::onDevResetDismissClick,
                )
            }
        }
        addContentView(composeView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun setupAppNotificationOverlay() {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val paymentAssetBrand by paymentAssetBrandProvider.brand.collectAsStateWithLifecycle()

                CompositionLocalProvider(LocalPaymentAssetBrand provides paymentAssetBrand) {
                    PolkadotTheme {
                        ObserveViewModelEvents(viewModel, appNotifier)

                        AppNotificationHost(modifier = Modifier.fillMaxSize(), notifier = appNotifier)
                    }
                }
            }
        }
        addContentView(composeView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun setupChainHealthBar() {
        findViewById<ComposeView>(R.id.connectionStatusBanner).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val model by viewModel.chainsHealth.collectAsStateWithLifecycle()
                val tooltipVisible by viewModel.isNetworkStatusTooltipVisible.collectAsStateWithLifecycle()
                PolkadotTheme {
                    ChainHealthBar(
                        model = model,
                        tooltipVisible = tooltipVisible,
                        onTooltipDismiss = viewModel::dismissNetworkStatusTooltip,
                    )
                }
            }
        }

        val navHost = findViewById<View>(R.id.rootNavHost)
        val barHeightPx = (ChainHealthBarDefaults.ContentHeight.value * resources.displayMetrics.density).roundToInt()

        // Keyboard animation frames reach the subtree through this callback and never through the apply
        // listener below, so both have to inflate or the content jumps while the IME slides in.
        ViewCompat.setWindowInsetsAnimationCallback(
            navHost,
            object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                override fun onProgress(
                    insets: WindowInsetsCompat,
                    runningAnimations: MutableList<WindowInsetsAnimationCompat>,
                ): WindowInsetsCompat = insets.inflateTopInsets(barHeightPx)
            },
        )

        ViewCompat.setOnApplyWindowInsetsListener(navHost) { _, insets ->
            insets.inflateTopInsets(barHeightPx)
        }
    }

    // Only the status-bar top: systemBars picks this up via its union, while setting the compound type
    // here would clobber navigationBars.top and push the chat input row upward.
    private fun WindowInsetsCompat.inflateTopInsets(extraTopPx: Int): WindowInsetsCompat {
        val statusBars = getInsets(WindowInsetsCompat.Type.statusBars())
        return WindowInsetsCompat.Builder(this)
            .setInsets(
                WindowInsetsCompat.Type.statusBars(),
                Insets.of(statusBars.left, statusBars.top + extraTopPx, statusBars.right, statusBars.bottom),
            )
            .build()
    }

    private fun setupRootNavBar() {
        val navHost = findViewById<View>(R.id.rootNavHost)
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val chainsHealth by viewModel.chainsHealth.collectAsStateWithLifecycle()
                PolkadotTheme {
                    RootNavBarHost(navController = navController, chainsHealth = chainsHealth, backdropSource = navHost)
                }
            }
        }
        addContentView(composeView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun setupChatExtensionOverlay() {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CompositionLocalProvider(LocalTimeFormatter provides timeFormatter) {
                    ChatExtensionOverlayHost(
                        navController = navController,
                        overlays = viewModel.chatOverlays,
                        isOnboarded = viewModel.isOnboarded,
                        bottomNavHeight = viewModel.bottomNavHeight,
                    )
                }
            }
        }
        addContentView(composeView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun setupPaymentsSetupNotice() {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val isVisible by viewModel.isPaymentsSetupNoticeVisible.collectAsStateWithLifecycle()
                PaymentsSetupNotice(
                    modifier = Modifier.fillMaxSize(),
                    isVisible = isVisible,
                    onDismissClick = viewModel::dismissPaymentsSetupNotice,
                )
            }
        }
        addContentView(composeView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun processIntent(intent: Intent, isRestored: Boolean) {
        val isReplayed = isRestored || (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (mediaShareReader.canRead(intent)) {
            if (!isReplayed) viewModel.handleMediaShare(mediaShareReader.read(intent))
            return
        }

        val uri = intent.data ?: return
        val explicitTap = !isReplayed && intent.action == Intent.ACTION_VIEW
        if (!viewModel.handleChatInviteLink(uri, explicitTap = explicitTap)) {
            viewModel.handleDeepLink(uri)
        }
    }
}

@get:StyleRes
private val PolkadotAppTheme.splashScreenTheme: Int
    get() = when (this) {
        PolkadotAppTheme.BerlinNight -> Resources.ID_NULL
        PolkadotAppTheme.BerlinDay -> RCommon.style.Theme_PolkadotApp_Splash_BerlinDay
        PolkadotAppTheme.Lisbon -> RCommon.style.Theme_PolkadotApp_Splash_Lisbon
        PolkadotAppTheme.Malta -> RCommon.style.Theme_PolkadotApp_Splash_Malta
        PolkadotAppTheme.Tokyo -> RCommon.style.Theme_PolkadotApp_Splash_Tokyo
    }
