package io.paritytech.polkadotapp.common.utils

import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ContractResultExecutorTest {
    private val launcher = mockk<ActivityResultLauncher<String>>(relaxed = true)
    private val callback = slot<ActivityResultCallback<String>>()
    private val registry = mockk<ActivityResultRegistry> {
        every { register(any(), any<ActivityResultContract<String, String>>(), capture(callback)) } returns launcher
    }
    private val activity = mockk<ComponentActivity> {
        every { activityResultRegistry } returns registry
    }
    private val handledOutputs = mutableListOf<String>()
    private val executor = RecordingExecutor()

    @Test
    fun `resumes with the handled output and unregisters the launcher once`() = runTest {
        val execution = async(start = CoroutineStart.UNDISPATCHED) { executor.execute() }

        callback.captured.onActivityResult("output")

        assertEquals(Result.success("handled output"), execution.await())
        verify(exactly = 1) { launcher.unregister() }
    }

    @Test
    fun `unregisters the launcher when the wait is cancelled before a result`() = runTest {
        val execution = async(start = CoroutineStart.UNDISPATCHED) { executor.execute() }

        execution.cancel()

        verify(exactly = 1) { launcher.unregister() }
    }

    @Test
    fun `ignores a result that arrives after cancellation`() = runTest {
        val execution = async(start = CoroutineStart.UNDISPATCHED) { executor.execute() }
        execution.cancel()

        callback.captured.onActivityResult("late output")

        assertEquals(emptyList<String>(), handledOutputs)
        verify(exactly = 1) { launcher.unregister() }
    }

    private inner class RecordingExecutor : ContractResultExecutor<String, String, String>(activity, mockk()) {
        override fun createInput(): String = "input"

        override fun handleResult(result: String): Result<String> {
            handledOutputs += result
            return Result.success("handled $result")
        }
    }
}
