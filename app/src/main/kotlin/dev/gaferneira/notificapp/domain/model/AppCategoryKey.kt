package dev.gaferneira.notificapp.domain.model

/**
 * Stable, non-localized values stored in [AppInfo.category] by the installed-apps repository;
 * the UI maps them to string resources.
 */
object AppCategoryKey {
    const val EMAIL = "email"
    const val MESSAGING = "messaging"
    const val FINANCIAL = "financial"
    const val SHOPPING = "shopping"
    const val TRANSPORT = "transport"
}
