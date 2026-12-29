plugins {
    alias(libs.plugins.quicktube.android.library.compose)
}

android {
    namespace = "com.edureminder.quicktube.chat.matrix"
}

dependencies {
    implementation(libs.matrix.sdk.android)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
}
