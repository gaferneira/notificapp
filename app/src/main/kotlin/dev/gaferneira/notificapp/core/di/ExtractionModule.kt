package dev.gaferneira.notificapp.core.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.gaferneira.notificapp.core.notification.NotificationNormalizer
import dev.gaferneira.notificapp.core.ui.StringResolver
import javax.inject.Singleton

/**
 * Dagger module for providing extraction-related dependencies.
 */
@Module
@InstallIn(SingletonComponent::class)
object ExtractionModule {

    /**
     * Provides the NotificationNormalizer.
     *
     * @return NotificationNormalizer instance
     */
    @Provides
    @Singleton
    fun provideNotificationNormalizer(): NotificationNormalizer = NotificationNormalizer()

    /** Provides a [StringResolver] backed by the application context. */
    @Provides
    @Singleton
    fun provideStringResolver(@ApplicationContext context: Context): StringResolver = StringResolver { id -> context.getString(id) }
}
