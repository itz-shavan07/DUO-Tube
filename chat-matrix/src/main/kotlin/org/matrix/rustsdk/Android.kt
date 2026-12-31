package org.matrix.rustsdk

import android.content.Context

/**
 * Exact JNI entrypoint expected by `matrix-sdk-ffi`'s `android_platform.rs`
 * (`#[jni_mangle("org.matrix.rustsdk.Android", "init")]`).
 *
 * `sdk-android:26.11.17` does not bundle this object in its AAR; calling [init] with the
 * application [Context] initializes the native `JavaVM` singleton and `rustls-platform-verifier`.
 */
object Android {
    init {
        System.loadLibrary("matrix_sdk_ffi")
    }

    @JvmStatic
    external fun init(context: Context)
}
