import java.util.Properties

plugins {
    alias(libs.plugins.quicktube.android.application)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing: CI passes RELEASE_* as environment variables; locally they come from local.properties.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
fun secret(name: String): String? = System.getenv(name) ?: localProps.getProperty(name)

android {
    namespace = "com.edureminder.quicktube"

    signingConfigs {
        // QA builds always use the stable local debug keystore created by the QA workflow.
        create("qaDebug") {
            storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            enableV1Signing = true
            enableV2Signing = true
        }
        val storePath = secret("RELEASE_KEYSTORE_PATH")
        if (storePath != null && file(storePath).exists()) {
            create("release") {
                storeFile = file(storePath)
                storePassword = secret("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = secret("RELEASE_KEY_ALIAS")
                keyPassword = secret("RELEASE_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    defaultConfig {
        applicationId = "com.savan5685k.duo"
        versionCode = (project.findProperty("appVersionCode") as String?)?.toInt() ?: 1
        versionName = (project.findProperty("appVersionName") as String?) ?: "${project.property("appVersionBase")}.0-dev"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += setOf("arm64-v8a", "armeabi-v7a") }
        val escape: (String?) -> String = { v -> "\"" + (v.orEmpty().replace("\\", "\\\\").replace("\"", "\\\"")) + "\"" }
        buildConfigField("String", "SPOTIFY_CLIENT_ID", escape(secret("SPOTIFY_CLIENT_ID")))
        buildConfigField("String", "SPOTIFY_REDIRECT_URI", escape(secret("SPOTIFY_REDIRECT_URI")?.takeIf { it.isNotBlank() } ?: "duotube://callback/spotify"))
        buildConfigField("String", "YOUTUBE_API_KEY", escape(secret("YOUTUBE_API_KEY")))
    }

    buildTypes {
        release {
            optimization { enable = true }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        create("qa") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("qaDebug")
            matchingFallbacks += "release"
            applicationIdSuffix = ".qa"
        }
    }
    buildFeatures { buildConfig = true }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES")
        jniLibs.useLegacyPackaging = true
        jniLibs.excludes += listOf("libavcodec.so", "libavutil.so", "libswresample.so", "libswscale.so", "libmedia3ext.so")
            .map { "**/$it" }
    }
}

dependencies {
    implementation(projects.chat.matrix)
    implementation(projects.core.model)
    implementation(projects.core.common)
    implementation(projects.core.designsystem)
    implementation(projects.core.ui)
    implementation(projects.core.navigation)
    implementation(projects.core.database)
    implementation(projects.core.datastore)
    implementation(projects.core.extractor)
    implementation(projects.core.data)
    implementation(projects.core.download)
    implementation(projects.core.media)
    implementation(projects.core.playerui)
    implementation(projects.core.downloadsheet)
    implementation(projects.core.ytdlp)
    implementation(projects.core.analytics)

    implementation(projects.feature.home)
    implementation(projects.feature.search)
    implementation(projects.feature.video)
    implementation(projects.feature.library)
    implementation(projects.feature.player)
    implementation(projects.feature.browser)
    implementation(projects.feature.settings)
    implementation(projects.feature.tools)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.video)
    implementation(libs.okhttp)
    implementation("com.airbnb.android:lottie-compose:6.6.2")

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(projects.core.extractor)
    androidTestImplementation(libs.okhttp)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
