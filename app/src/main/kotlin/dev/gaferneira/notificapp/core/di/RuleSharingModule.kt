package dev.gaferneira.notificapp.core.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.gaferneira.notificapp.core.rulesharing.RuleFileStore
import dev.gaferneira.notificapp.core.ui.utils.AndroidRuleFileStore

/** Binds the Android implementation of the rules file writer. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class RuleSharingModule {

    @Binds
    abstract fun bindRuleFileStore(impl: AndroidRuleFileStore): RuleFileStore
}
