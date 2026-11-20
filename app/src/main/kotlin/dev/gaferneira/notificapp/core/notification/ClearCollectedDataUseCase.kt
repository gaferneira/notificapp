package dev.gaferneira.notificapp.core.notification

import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import javax.inject.Inject

/**
 * Clears all collected data: notifications plus all rule executions and extracted field values
 * (unlike retention, which only removes raw notifications). Rules and monitored apps are deliberately kept.
 *
 * Goes through [NotificationRepository] (ADR 005); failures arrive already mapped to `Failure` (ADR 006).
 */
class ClearCollectedDataUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
) {
    suspend operator fun invoke(): Result<Unit> = notificationRepository.deleteAll()
}
