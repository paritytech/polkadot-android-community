package io.paritytech.polkadotapp.tools_passkeys_impl.data

import android.app.PendingIntent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.fido.fido2.Fido2ApiClient
import com.google.android.gms.fido.fido2.api.common.PublicKeyCredentialCreationOptions
import com.google.android.gms.tasks.OnCanceledListener
import com.google.android.gms.tasks.OnCompleteListener
import com.google.android.gms.tasks.Task
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.paritytech.polkadotapp.common.utils.ActivityResultLostException
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRelyingParty
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.prfPasskey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class PasskeyFido2RegistrationLifecycleTest {
    private val registration = mockk<PendingIntent> {
        every { intentSender } returns mockk()
    }
    private val lifecycleObserver = slot<LifecycleEventObserver>()
    private val activity = registeringActivity()
    private val fido2ApiClient = mockk<Fido2ApiClient> {
        every { getRegisterPendingIntent(any<PublicKeyCredentialCreationOptions>()) } returns completedTask(registration)
    }
    private val coroutineDispatchers = mockk<CoroutineDispatchers> {
        every { main } returns Dispatchers.Unconfined
    }
    private val fido2Codec = mockk<PasskeyFido2Codec> {
        every { creationOptions(any()) } returns Result.success(mockk())
    }
    private val fido2Registration = PasskeyFido2Registration(fido2ApiClient, fido2Codec, coroutineDispatchers)
    private val options = PasskeyCreationOptions.prfPasskey(
        rp = PasskeyRelyingParty(id = "wallet.example.org", name = "Wallet"),
        userName = "Alice",
        prfSalt = ByteArray(32),
    )

    @Test
    fun `a registration lost to a destroyed activity fails as a lost result`() = runTest {
        val launch = async(start = CoroutineStart.UNDISPATCHED) { fido2Registration.register(activity, options) }

        destroyActivity()

        val error = launch.await().exceptionOrNull()
        assertTrue("Expected ActivityResultLostException, got $error", error is ActivityResultLostException)
    }

    private fun destroyActivity() {
        lifecycleObserver.captured.onStateChanged(activity, Lifecycle.Event.ON_DESTROY)
    }

    private fun registeringActivity(): ComponentActivity {
        val resultLauncher = mockk<ActivityResultLauncher<IntentSenderRequest>>(relaxed = true)
        val registry = mockk<ActivityResultRegistry> {
            every {
                register(any(), any<ActivityResultContract<IntentSenderRequest, ActivityResult>>(), any())
            } returns resultLauncher
        }
        val activityLifecycle = mockk<Lifecycle>(relaxed = true) {
            every { addObserver(capture(lifecycleObserver)) } returns Unit
        }
        return mockk {
            every { activityResultRegistry } returns registry
            every { lifecycle } returns activityLifecycle
        }
    }

    private fun completedTask(result: PendingIntent): Task<PendingIntent> {
        val task = mockk<Task<PendingIntent>> {
            every { isSuccessful } returns true
            every { exception } returns null
            every { this@mockk.result } returns result
            every { addOnCanceledListener(any<OnCanceledListener>()) } returns this@mockk
        }
        every { task.addOnCompleteListener(any<OnCompleteListener<PendingIntent>>()) } answers {
            firstArg<OnCompleteListener<PendingIntent>>().onComplete(task)
            task
        }
        return task
    }
}
