plugins {
    alias(libs.plugins.quicktube.android.library.compose)
}

android {
    namespace = "com.edureminder.quicktube.chat.matrix"
}

dependencies {
    implementation(projects.core.designsystem)
    implementation(libs.matrix.sdk.android)
    // Required at runtime by Matrix Rust SDK's rustls-platform-verifier JNI backend.
    implementation(libs.rustls.platform.verifier)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.livekit.android)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    testImplementation(libs.org.json)
}
