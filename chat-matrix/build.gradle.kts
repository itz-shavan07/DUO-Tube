plugins {
    alias(libs.plugins.quicktube.android.library.compose)
}

android {
    namespace = "com.edureminder.quicktube.chat.matrix"
}

dependencies {
    // Matrix SDK is intentionally not added in this bootstrap commit.
    // See docs/MATRIX_INTEGRATION_AUDIT.md for the verified artifact/toolchain
    // compatibility and native-size gate required before selecting a release.
}
