package com.edureminder.quicktube.chat.matrix.di

import com.edureminder.quicktube.chat.matrix.data.MatrixClientRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val matrixModule = module {
    single { MatrixClientRepository(androidContext()) }
}
