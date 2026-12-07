package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer

import io.paritytech.polkadotapp.common.presentation.navigation.ReturnableRouter
import io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender.DeviceTransferSenderPayload

interface DeviceTransferRouter : ReturnableRouter {
    fun openMain()

    fun openDeviceTransferReceiver()

    fun openDeviceTransferSender(payload: DeviceTransferSenderPayload)
}
