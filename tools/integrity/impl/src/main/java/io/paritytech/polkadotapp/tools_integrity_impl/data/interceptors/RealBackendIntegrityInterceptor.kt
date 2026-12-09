package io.paritytech.polkadotapp.tools_integrity_impl.data.interceptors

import io.paritytech.polkadotapp.common.utils.InformationSize.Companion.kilobytes
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_integrity_api.domain.error.IntegrityError
import io.paritytech.polkadotapp.tools_integrity_api.interceptors.BackendIntegrityInterceptor
import io.paritytech.polkadotapp.tools_integrity_impl.data.api.IntegrityApi
import io.paritytech.polkadotapp.tools_integrity_impl.data.integrity.IntegrityParamsInjector
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import retrofit2.Retrofit
import javax.inject.Inject

class RealBackendIntegrityInterceptor @Inject constructor(
    private val integrityParamsInjectors: List<@JvmSuppressWildcards IntegrityParamsInjector>,
    private val json: Json,
) : BackendIntegrityInterceptor() {
    lateinit var integrityApi: IntegrityApi

    override fun initRetrofit(retrofit: Retrofit) {
        this.integrityApi = retrofit.create(IntegrityApi::class.java)
    }

    override fun proceedWithIntegrity(chain: Interceptor.Chain): Result<Response> {
        return proceedWithInjectors(chain, integrityParamsInjectors)
    }

    private fun proceedWithInjectors(
        chain: Interceptor.Chain,
        injectors: List<IntegrityParamsInjector>,
    ): Result<Response> {
        val result = buildInterceptedRequest(chain.request(), injectors.first()).map(chain::proceed)
        val fallbackInjectors = injectors.drop(1)
        if (fallbackInjectors.isEmpty() || !result.isAttestationRejectedOrUnavailable()) return result

        result.onSuccess(Response::close)
        return proceedWithInjectors(chain, fallbackInjectors)
    }

    private fun buildInterceptedRequest(request: Request, injector: IntegrityParamsInjector): Result<Request> {
        return runBlocking {
            val requestBuilder = request.newBuilder()

            runCancellableCatching { integrityApi.fetchChallenge().challenge }
                // The challenge round trip is plain networking, so a failure here is retryable.
                .mapError { IntegrityError.AttestationTransient }
                .flatMap { challenge ->
                    injector(requestBuilder, integrityApi, challenge)
                }
                .map { requestBuilder.build() }
                .logFailure("Failed to add integrity headers")
        }
    }

    private fun Result<Response>.isAttestationRejectedOrUnavailable(): Boolean = fold(
        onSuccess = { response -> response.isAttestationRejected() },
        onFailure = { error -> error == IntegrityError.AttestationUnavailable },
    )

    private fun Response.isAttestationRejected(): Boolean {
        if (code != HTTP_FORBIDDEN) return false

        return runCatching {
            json.decodeFromString<AuthErrorResponse>(peekBody(MAX_ERROR_BODY_SIZE.inWholeBytes).string())
        }
            .map { it.error == ERROR_INTEGRITY_FAILED }
            .getOrDefault(false)
    }

    private companion object {
        const val HTTP_FORBIDDEN = 403
        const val ERROR_INTEGRITY_FAILED = "INTEGRITY_FAILED"
        val MAX_ERROR_BODY_SIZE = 64.kilobytes
    }
}

@Serializable
private class AuthErrorResponse(
    val error: String?,
)
