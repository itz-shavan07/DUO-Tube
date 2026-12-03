package com.edureminder.quicktube.feature.home

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val homeModule = module {
    viewModel { HomeViewModel(get(), get(), get(), get(), get()) }
    viewModel { YouTubeSearchViewModel(get(), get(), get()) }
    viewModel { MusicViewModel(get()) }
    viewModel { BulkViewModel(get(), get(), get()) }
    viewModel { p -> BulkJobViewModel(p.get(), get(), get()) }
}


/** Android YouTube edition: register only the YouTube feed and its in-tab search. */
val youtubeHomeModule = module {
    viewModel { HomeViewModel(get(), get(), get(), get(), get()) }
    viewModel { YouTubeSearchViewModel(get(), get(), get()) }
}
