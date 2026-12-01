package dev.gaferneira.notificapp.features.ruletemplates.viewmodel

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplates
import dev.gaferneira.notificapp.core.ui.StringResolver
import dev.gaferneira.notificapp.core.ui.mvi.MviViewModel
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplateItem
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesEffect
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesEvent
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesUiState
import dev.gaferneira.notificapp.features.ruletemplates.domain.RankRuleTemplatesUseCase
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class RuleTemplatesViewModel @Inject constructor(
    private val rankRuleTemplates: RankRuleTemplatesUseCase,
    private val strings: StringResolver,
) : MviViewModel<RuleTemplatesUiState, RuleTemplatesEvent, RuleTemplatesEffect>(initialState()) {

    /** Every template, curated order first and re-ordered once ranking arrives; the category filter is applied on top. */
    private var ranked: List<RuleTemplateItem> = curatedItems()

    init {
        loadRanking()
    }

    override fun onEvent(event: RuleTemplatesEvent) {
        when (event) {
            is RuleTemplatesEvent.OnCategorySelected -> selectCategory(event.category)
            is RuleTemplatesEvent.OnTemplateClick ->
                sendEffect(RuleTemplatesEffect.OpenRuleEditor(event.template.assetFileName))
            RuleTemplatesEvent.OnStartFromScratch -> sendEffect(RuleTemplatesEffect.OpenRuleEditor(null))
        }
    }

    private fun loadRanking() {
        viewModelScope.launch {
            try {
                val localizedNames = RuleTemplates.all.associate { it.assetFileName to strings.get(it.nameRes) }
                ranked = rankRuleTemplates(localizedNames)
                setState { copy(templates = itemsFor(ranked, selectedCategory)) }
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                Timber.w(e, "Template ranking failed, keeping curated order")
            }
        }
    }

    private fun selectCategory(category: String?) {
        setState { copy(selectedCategory = category, templates = itemsFor(ranked, category)) }
    }

    private companion object {
        fun curatedItems() = RuleTemplates.all.map { RuleTemplateItem(info = it) }

        fun initialState() = RuleTemplatesUiState(
            categories = RuleTemplates.all.map { it.category }.distinct().toImmutableList(),
            templates = itemsFor(curatedItems(), null),
        )

        fun itemsFor(items: List<RuleTemplateItem>, category: String?) = items
            .filter { category == null || it.info.category == category }
            .toImmutableList()
    }
}
