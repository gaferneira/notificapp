package dev.gaferneira.notificapp.features.ruletemplates.domain

import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.core.rulesharing.RuleJsonCodec
import dev.gaferneira.notificapp.core.rulesharing.RuleJsonCodec.withFreshIdentityForImport
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplates
import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import dev.gaferneira.notificapp.domain.repository.RuleRepository
import dev.gaferneira.notificapp.domain.repository.RuleTemplateRepository
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplateItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

/**
 * Loads the bundled templates, recent notifications and the user's rules and ranks the templates
 * by local relevance with [TemplateRanker]. Every failure degrades gracefully: an unreadable
 * template loses its evidence, unreadable history or rules fall back to the curated order.
 */
class RankRuleTemplatesUseCase @Inject constructor(
    private val templateRepository: RuleTemplateRepository,
    private val notificationRepository: NotificationRepository,
    private val ruleRepository: RuleRepository,
    private val ranker: TemplateRanker,
    @Dispatcher(DispatcherType.Default) private val defaultDispatcher: CoroutineDispatcher,
) {

    /** @param localizedNames localized template name by asset file name, for the "already added" check */
    suspend operator fun invoke(
        localizedNames: Map<String, String> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis(),
    ): List<RuleTemplateItem> {
        val curated = RuleTemplates.all.map { RuleTemplateItem(info = it, matchCount = null, isAdded = false) }
        val notifications = notificationRepository
            .getNotificationsForBacktest(targetPackages = null, limit = RECENT_NOTIFICATION_LIMIT)
            .getOrElse { e ->
                Timber.w(e, "Template ranking: history unavailable, using curated order")
                return curated
            }
        val userRules = ruleRepository.getAllRules().getOrElse { e ->
            Timber.w(e, "Template ranking: rules unavailable, treating none as added")
            emptyList()
        }
        return withContext(defaultDispatcher) {
            val candidates = RuleTemplates.all.map { info ->
                TemplateCandidate(info = info, rule = decode(info.assetFileName), localizedName = localizedNames[info.assetFileName])
            }
            ranker.rank(candidates, notifications, userRules, nowMillis)
        }
    }

    private suspend fun decode(assetFileName: String) = templateRepository.getTemplateText(assetFileName)
        .mapCatching { RuleJsonCodec.decode(it).getOrThrow().single().rule.withFreshIdentityForImport() }
        .onFailure { Timber.w(it, "Template ranking: cannot decode $assetFileName") }
        .getOrNull()

    private companion object {
        /** Bounds the dry-run cost: at most this many of the most recent notifications are evaluated per template. */
        const val RECENT_NOTIFICATION_LIMIT = 300
    }
}
