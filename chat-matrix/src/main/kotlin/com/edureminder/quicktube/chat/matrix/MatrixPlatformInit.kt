package com.edureminder.quicktube.chat.matrix

import android.content.Context
import org.matrix.rustcomponents.sdk.ClientException
import org.matrix.rustcomponents.sdk.LogLevel
import org.matrix.rustcomponents.sdk.TracingConfiguration
import org.matrix.rustcomponents.sdk.initPlatform
import org.matrix.rustsdk.Android
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Idempotent bootstrapper for Matrix Rust SDK's Android JNI platform and TLS verifier.
 *
 * Must run synchronously before any `ClientBuilder` or HTTPS request is executed:
 * 1. `org.matrix.rustsdk.Android.init(appContext)` initializes `JavaVM` + `rustls-platform-verifier`.
 * 2. `initPlatform(...)` sets up Rust tracing and the Tokio runtime.
 */
object MatrixPlatformInit {
    private val initialized = AtomicBoolean(false)

    @Synchronized
    fun ensureInitialized(context: Context) {
        if (initialized.get()) return
        val appContext = context.applicationContext ?: context
        Android.init(appContext)
        try {
            initPlatform(
                config = TracingConfiguration(
                    logLevel = LogLevel.WARN,
                    traceLogPacks = emptyList(),
                    extraTargets = emptyList(),
                    writeToStdoutOrSystem = true,
                    writeToFiles = null,
                    sentryConfig = null,
                ),
                useLightweightTokioRuntime = false,
            )
        } catch (error: ClientException) {
            // Safe to ignore if a prior initialization already registered the global tracing subscriber.
            if (error.message?.contains("logger already initialized", ignoreCase = true) != true) {
                throw error
            }
        }
        initialized.set(true)
    }
}
