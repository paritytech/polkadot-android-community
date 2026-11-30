package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer

import io.paritytech.polkadotapp.common.presentation.navigation.ReturnableRouter

interface DeviceTransferRouter : ReturnableRouter {
    fun openMain()

    fun openDeviceTransferReceiver()
}
