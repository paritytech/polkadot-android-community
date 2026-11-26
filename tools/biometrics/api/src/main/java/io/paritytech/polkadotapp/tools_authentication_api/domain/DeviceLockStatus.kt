package io.paritytech.polkadotapp.tools_authentication_api.domain

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL

interface DeviceLockStatus {
    /**
     * Returns whether the phone has a screen lock (PIN, pattern, password or biometrics) set.
     */
    fun isDeviceSecure(): Boolean
}

/**
 * Returns an Intent for the system screen where the user sets a screen lock.
 */
fun screenLockSettingsIntent(): Intent {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return Intent(Settings.ACTION_SECURITY_SETTINGS)

    return Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
        putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
    }
}
