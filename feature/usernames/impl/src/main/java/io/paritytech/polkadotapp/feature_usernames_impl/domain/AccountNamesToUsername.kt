package io.paritytech.polkadotapp.feature_usernames_impl.domain

import io.paritytech.polkadotapp.feature_dotns_gateway_api.domain.model.DotNsAccountNames
import io.paritytech.polkadotapp.feature_usernames_api.domain.model.Username

fun DotNsAccountNames.liteUsername(): Username? = liteLabel?.let(Username::fromFullValue)

fun DotNsAccountNames.fullUsername(): Username? = fullLabel?.let(Username::fromFullValue)

fun DotNsAccountNames.preferredUsername(): Username? = fullUsername() ?: liteUsername()
