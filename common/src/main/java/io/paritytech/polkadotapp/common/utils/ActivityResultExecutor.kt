package io.paritytech.polkadotapp.common.utils

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts

abstract class ActivityResultExecutor<T>(
    activity: ComponentActivity
) : ContractResultExecutor<Intent, ActivityResult, T>(activity, ActivityResultContracts.StartActivityForResult()) {
    protected abstract fun createIntent(): Intent

    final override fun createInput(): Intent = createIntent()
}
