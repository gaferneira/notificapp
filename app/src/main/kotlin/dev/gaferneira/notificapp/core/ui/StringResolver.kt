package dev.gaferneira.notificapp.core.ui

import androidx.annotation.StringRes

/**
 * Resolves string resources to plain text inside ViewModels, for the rare case where a localized
 * string becomes user data (e.g. default field names). Prefer [UiText] for anything displayed.
 */
fun interface StringResolver {
    fun get(@StringRes id: Int): String
}
