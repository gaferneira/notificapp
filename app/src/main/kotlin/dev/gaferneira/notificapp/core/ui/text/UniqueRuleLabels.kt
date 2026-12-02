package dev.gaferneira.notificapp.core.ui.text

/**
 * Display label per rule id for [rules] (id to name): rules sharing a name get a numeric suffix
 * ("Bank", "Bank (2)"), ordered by id so a rule keeps its label as others come and go. Unique
 * names are returned unchanged. Repeated ids are collapsed.
 */
fun uniqueRuleLabels(rules: Collection<Pair<String, String>>): Map<String, String> {
    val labels = LinkedHashMap<String, String>()
    rules.distinctBy { it.first }.groupBy { it.second }.forEach { (name, group) ->
        if (group.size == 1) {
            labels[group.single().first] = name
        } else {
            group.sortedBy { it.first }.forEachIndexed { index, (id, _) ->
                labels[id] = if (index == 0) name else "$name (${index + 1})"
            }
        }
    }
    return labels
}
