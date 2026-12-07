package io.paritytech.polkadotapp.feature_device_sync_impl.presentation.deviceTransfer.sender

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
class DeviceTransferSenderPayload(
    val deviceModel: String,
    val operatingSystem: String,
) : Parcelable
