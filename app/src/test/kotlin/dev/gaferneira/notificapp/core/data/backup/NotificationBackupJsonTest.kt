package dev.gaferneira.notificapp.core.data.backup

import dev.gaferneira.notificapp.core.data.local.entity.NotificationEntity
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NotificationBackupJsonTest {

    private val legacyJson = """
        {"id":"n1","packageName":"com.bank","appName":"Bank","title":"t","content":"c","rawContent":"raw","timestamp":100}
    """.trimIndent()

    @Test
    fun `a backup row without utcOffsetMinutes restores with the default offset`() {
        val entity = BackupArchive.json.decodeFromString<NotificationEntity>(legacyJson)

        entity.utcOffsetMinutes shouldBe 0
    }

    @Test
    fun `utcOffsetMinutes survives a backup round trip`() {
        val entity = BackupArchive.json.decodeFromString<NotificationEntity>(legacyJson).copy(utcOffsetMinutes = -210)

        val encoded = BackupArchive.json.encodeToString(NotificationEntity.serializer(), entity)

        BackupArchive.json.decodeFromString<NotificationEntity>(encoded).utcOffsetMinutes shouldBe -210
    }
}
