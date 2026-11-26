import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties

plugins {
    id("polkadotapp.android.library")
    id("polkadotapp.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.paritytech.polkadotapp.tools_backup_impl"
    val localProperties = gradleLocalProperties(rootDir, providers)

    flavorDimensions += "distribution"

    productFlavors {
        create("gp") {
            dimension = "distribution"
            buildConfigString("PASSKEY_RP_ID", localProperties.readSecretOrThrow("PASSKEY_RP_ID"))
        }
        create("vanilla") {
            dimension = "distribution"
            buildConfigString("PASSKEY_RP_ID", "")
        }
    }
}

dependencies {
    api(project(":tools:backup:api"))

    implementation(project(":tools:common"))
    implementation(project(":tools:passkeys-webauthn"))

    implementation(libs.androidx.credentials.core)
    implementation(libs.androidx.credentials.play)
    implementation(libs.google.play.services.fido)
    implementation(libs.kotlinx.serialization.cbor)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
}
