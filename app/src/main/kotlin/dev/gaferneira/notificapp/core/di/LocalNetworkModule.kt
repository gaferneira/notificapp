package dev.gaferneira.notificapp.core.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.gaferneira.notificapp.core.network.AndroidLocalNetworkAccess
import dev.gaferneira.notificapp.domain.network.LocalNetworkAccess

/** Binds the Android-backed [LocalNetworkAccess] (Android 17 local-network permission check). */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class LocalNetworkModule {

    @Binds
    abstract fun bindLocalNetworkAccess(impl: AndroidLocalNetworkAccess): LocalNetworkAccess
}
