package dev.gaferneira.notificapp.core.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.gaferneira.notificapp.core.crash.FileCrashReportStore
import dev.gaferneira.notificapp.domain.CrashReportStore
import java.io.File
import javax.inject.Singleton

/** Provides the app-private crash report store. */
@Module
@InstallIn(SingletonComponent::class)
internal object CrashModule {

    @Provides
    @Singleton
    fun provideFileCrashReportStore(@ApplicationContext context: Context): FileCrashReportStore = FileCrashReportStore(File(context.filesDir, "crash/last_crash_report.txt"))

    @Provides
    fun provideCrashReportStore(store: FileCrashReportStore): CrashReportStore = store
}
