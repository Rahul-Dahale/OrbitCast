package com.orbitcast.app.di

import android.content.Context
import android.os.Build
import com.orbitcast.core.client.Downloader
import com.orbitcast.core.discovery.NsdAdvertiser
import com.orbitcast.core.discovery.NsdBrowser
import com.orbitcast.core.library.FileRepository
import com.orbitcast.core.library.LibraryStore
import com.orbitcast.core.library.SafFileRepository
import com.orbitcast.core.server.ClientTracker
import com.orbitcast.core.server.HostSettings
import com.orbitcast.core.server.OrbitServer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** :core has no Hilt dependency; the app wires its pieces together here. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun libraryStore(@ApplicationContext context: Context) = LibraryStore(context)

    @Provides @Singleton
    fun safRepository(@ApplicationContext context: Context, store: LibraryStore) =
        SafFileRepository(context, store)

    @Provides @Singleton
    fun fileRepository(repo: SafFileRepository): FileRepository = repo

    @Provides @Singleton
    fun clientTracker() = ClientTracker()

    @Provides @Singleton
    fun nsdAdvertiser(@ApplicationContext context: Context) = NsdAdvertiser(context)

    @Provides @Singleton
    fun nsdBrowser(@ApplicationContext context: Context) = NsdBrowser(context)

    @Provides @Singleton
    fun downloader(@ApplicationContext context: Context) = Downloader(context)

    @Provides @Singleton
    fun hostSettings(@ApplicationContext context: Context) = HostSettings(context)

    @Provides @Singleton
    fun orbitServer(repository: FileRepository, tracker: ClientTracker, settings: HostSettings) =
        OrbitServer(repository, tracker, deviceName = Build.MODEL, pinProvider = { settings.activePin() })
}
