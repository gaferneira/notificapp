package dev.gaferneira.notificapp.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.gaferneira.notificapp.BuildConfig
import dev.gaferneira.notificapp.core.network.ConnectionPhaseListener
import dev.gaferneira.notificapp.domain.model.WebhookAuth
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

private const val TIMEOUT_SECONDS = 10L
private const val HTTP_LOG_TAG = "OkHttp"

/**
 * Dagger module for the app's network client (webhook test payload + delivery, ADR 012).
 *
 * Release builds add no logging interceptor - request/response headers and bodies must never be
 * dumped, since they can carry [WebhookAuth] secrets (the webhook no-log guarantee, see ADR 012). Debug builds
 * log full traffic (BODY) to logcat under the [HTTP_LOG_TAG] tag for development, with the
 * `Authorization` and default API-key header values redacted. A user-named API-key header is NOT
 * redacted in debug builds - see the debug-build exception in `docs/specs/webhook-management/spec.md`.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .eventListenerFactory(ConnectionPhaseListener.FACTORY)
        .apply { if (BuildConfig.DEBUG) addInterceptor(debugHttpLoggingInterceptor()) }
        .build()

    private fun debugHttpLoggingInterceptor(): HttpLoggingInterceptor = HttpLoggingInterceptor { message ->
        Timber.tag(HTTP_LOG_TAG).d(message)
    }.apply {
        level = HttpLoggingInterceptor.Level.BODY
        redactHeader(WebhookAuth.AUTHORIZATION_HEADER)
        redactHeader(WebhookAuth.DEFAULT_API_KEY_HEADER_NAME)
    }
}
