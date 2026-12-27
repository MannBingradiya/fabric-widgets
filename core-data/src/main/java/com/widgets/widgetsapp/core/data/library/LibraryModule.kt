package com.widgets.widgetsapp.core.data.library

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Hilt binding for the user's library. */
@Module
@InstallIn(SingletonComponent::class)
interface LibraryModule {
    @Binds
    fun library(impl: RoomLibraryRepository): LibraryRepository
}
