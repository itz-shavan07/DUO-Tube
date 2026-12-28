plugins {
    alias(libs.plugins.quicktube.android.feature)
}

dependencies {
    implementation(libs.androidx.documentfile)
    implementation(projects.core.media)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.coil.video)
    implementation(projects.core.download)
}
