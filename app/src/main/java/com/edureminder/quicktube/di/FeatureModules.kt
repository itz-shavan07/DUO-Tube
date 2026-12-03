package com.edureminder.quicktube.di

import com.edureminder.quicktube.feature.home.youtubeHomeModule
import com.edureminder.quicktube.feature.library.libraryModule
import com.edureminder.quicktube.feature.settings.settingsModule
import com.edureminder.quicktube.feature.video.videoModule

/** Only the modules reachable in the YouTube edition are installed in the Android app. */
val featureModules = listOf(appModule, youtubeHomeModule, videoModule, libraryModule, settingsModule)
