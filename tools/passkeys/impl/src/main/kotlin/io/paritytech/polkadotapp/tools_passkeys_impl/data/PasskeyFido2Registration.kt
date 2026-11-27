package io.paritytech.polkadotapp.tools_passkeys_impl.data

import android.app.PendingIntent
import androidx.activity.ComponentActivity
import com.google.android.gms.fido.fido2.Fido2ApiClient
import com.google.android.gms.fido.fido2.api.common.PublicKeyCredential
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.tools_common.executeSuspend
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRegistrationResponse
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class PasskeyFido2Registration @Inject constructor(
    private val fido2ApiClient: Fido2ApiClient,
    private val fido2Codec: PasskeyFido2Codec,
    private val coroutineDispatchers: CoroutineDispatchers,
) {
    suspend fun register(
        activity: ComponentActivity,
        options: PasskeyCreationOptions,
    ): Result<PasskeyRegistrationResponse> {
        return registrationIntent(options)
            .flatMap { registration -> launchRegistration(activity, registration) }
            .flatMap(fido2Codec::decodeRegistration)
    }

    private suspend fun registrationIntent(options: PasskeyCreationOptions): Result<PendingIntent> {
        return fido2Codec.creationOptions(options)
            .flatMap { fido2Options -> fido2ApiClient.getRegisterPendingIntent(fido2Options).executeSuspend() }
    }

    private suspend fun launchRegistration(
        activity: ComponentActivity,
        registration: PendingIntent,
    ): Result<PublicKeyCredential> = withContext(coroutineDispatchers.main) {
        PasskeyRegistrationExecutor(activity, registration).execute()
    }
}
