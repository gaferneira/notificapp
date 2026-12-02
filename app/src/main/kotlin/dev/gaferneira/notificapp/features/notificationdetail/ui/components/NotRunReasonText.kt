package dev.gaferneira.notificapp.features.notificationdetail.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.text.displayText
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.NotRunReason

/** The one line under a rule that did not run. [appName] is the notification's app. */
@Composable
internal fun NotRunReason.text(appName: String): String = when (this) {
    NotRunReason.Off -> stringResource(R.string.notification_detail_reason_off)
    NotRunReason.ExcludedApp -> stringResource(R.string.notification_detail_reason_excluded, appName)
    is NotRunReason.ConditionFailed -> conditionText()
    is NotRunReason.WouldMatchNow -> stringResource(
        if (ruleChanged) R.string.notification_detail_reason_would_match_changed else R.string.notification_detail_reason_would_match,
    )
    NotRunReason.WrongApp -> stringResource(R.string.notification_detail_reason_wrong_app, appName)
    NotRunReason.Inconclusive -> stringResource(R.string.notification_detail_reason_inconclusive)
    NotRunReason.Other -> stringResource(R.string.notification_detail_reason_other)
}

@Composable
private fun NotRunReason.ConditionFailed.conditionText(): String = when {
    noneMatched && condition != null -> {
        val text = condition.displayText(fieldNames)
        if (otherConditions > 0) {
            stringResource(R.string.notification_detail_reason_none_matched_more, text, otherConditions)
        } else {
            stringResource(R.string.notification_detail_reason_none_matched_one, text)
        }
    }
    noneMatched -> stringResource(R.string.notification_detail_reason_none_matched)
    condition != null -> stringResource(R.string.notification_detail_reason_condition, condition.displayText(fieldNames))
    else -> stringResource(R.string.notification_detail_reason_conditions)
}
