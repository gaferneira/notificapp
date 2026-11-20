package dev.gaferneira.notificapp.core.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.gaferneira.notificapp.BuildConfig
import dev.gaferneira.notificapp.core.backup.BackupCrypto
import dev.gaferneira.notificapp.core.backup.BackupFileStore
import dev.gaferneira.notificapp.core.data.repository.BackupRepositoryImpl
import dev.gaferneira.notificapp.core.ui.utils.AndroidBackupFileStore
import dev.gaferneira.notificapp.domain.repository.BackupRepository
import javax.inject.Qualifier

/** The app's `versionName`, recorded in a backup manifest. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppVersionName

/** Bindings for encrypted backup and restore. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class BackupModule {

    @Binds
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    abstract fun bindBackupFileStore(impl: AndroidBackupFileStore): BackupFileStore

    companion object {
        @Provides
        fun provideBackupCrypto(): BackupCrypto = BackupCrypto()

        @Provides
        @AppVersionName
        fun provideAppVersionName(): String = BuildConfig.VERSION_NAME
    }
}
