package io.paritytech.polkadotapp.app.root.presentation.main

import android.Manifest
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.app.root.domain.main.MainInteractor
import io.paritytech.polkadotapp.app.root.navigation.NavigationHolder
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.presentation.tabs.BottomTab
import io.paritytech.polkadotapp.common.utils.permissions.PermissionAsker
import io.paritytech.polkadotapp.common.utils.permissions.isGranted
import io.paritytech.polkadotapp.common.utils.stateInBackground
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainUiState(
    val currentTab: BottomTab,
    val showFullScreenCallPermissionPrompt: Boolean,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val navigationHolder: NavigationHolder,
    private val permissionAsker: PermissionAsker,
    private val interactor: MainInteractor
) : BaseViewModel() {
    private val fullScreenCallPermissionPrompt = MutableStateFlow(false)

    // Selected tab lives in the shared NavigationHolder (so the root navigation bar drives it too).
    val state: StateFlow<MainUiState> = combine(
        navigationHolder.currentTab,
        fullScreenCallPermissionPrompt,
        ::MainUiState,
    ).stateInBackground(
        initialValue = MainUiState(
            currentTab = navigationHolder.currentTab.value,
            showFullScreenCallPermissionPrompt = false,
        )
    )

    init {
        interactor.initialize()

        launch {
            val notifications = permissionAsker.askPermission(Manifest.permission.POST_NOTIFICATIONS)
            if (notifications.isGranted() && interactor.shouldAskFullScreenCallPermission()) {
                fullScreenCallPermissionPrompt.value = true
            }
        }
    }

    fun fullScreenCallPermissionPromptHandled() {
        interactor.markFullScreenCallPermissionAsked()
        fullScreenCallPermissionPrompt.value = false
    }
}
