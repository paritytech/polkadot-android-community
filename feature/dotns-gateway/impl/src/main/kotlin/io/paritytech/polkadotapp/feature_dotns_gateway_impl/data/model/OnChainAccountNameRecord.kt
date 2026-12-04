package io.paritytech.polkadotapp.feature_dotns_gateway_impl.data.model

import androidx.annotation.Keep
import io.paritytech.polkadotapp.feature_dotns_gateway_api.domain.model.DotNsAccountNames
import kotlinx.serialization.Serializable

@Keep
@Serializable
class OnChainAccountNameRecord(
    val lite: OnChainNameEntry?,
    val full: OnChainNameEntry?,
)

@Keep
@Serializable
class OnChainNameEntry(
    val label: String,
)

fun OnChainAccountNameRecord.toDomain(): DotNsAccountNames {
    return DotNsAccountNames(liteLabel = lite?.label, fullLabel = full?.label)
}
