package dev.gaferneira.notificapp.core.data.repository

// FROZEN at the introduction of backup container v2 (optional hint + unencrypted mode) — never edit or
// regenerate the fixtures; if this fails you broke files users already have.

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.gaferneira.notificapp.core.backup.BackupCrypto
import dev.gaferneira.notificapp.core.backup.BackupFailure
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.preferences.UserPreferencesLocalDataSource
import dev.gaferneira.notificapp.domain.model.BackupEnvelope
import dev.gaferneira.notificapp.domain.model.BackupSection
import dev.gaferneira.notificapp.domain.model.preferences.UserPreferences
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

/**
 * Restores the frozen `frozen/backup-v2` container files (complete backup files, written once by the
 * v2 writer: one encrypted with a hint, one unencrypted) with the CURRENT code. The archive inside is
 * the same content as `frozen/backup-v1`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FrozenBackupV2RestoreTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: BackupRepositoryImpl
    private val preferences: UserPreferencesLocalDataSource = mockk()
    private var storedPreferences = UserPreferences()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        coEvery { preferences.getUserPreferences() } answers { Result.success(storedPreferences) }
        coEvery { preferences.updateUserPreferences(any()) } answers {
            storedPreferences = firstArg<(UserPreferences) -> UserPreferences>()(storedPreferences)
            Result.success(Unit)
        }
        repository = BackupRepositoryImpl(database, database.backupDao(), preferences, BackupCrypto(), "9.9.9", Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `encrypted file with a hint exposes the hint and restores with its password`() = runBlocking<Unit> {
        repository.readEnvelope(open(ENCRYPTED)).getOrThrow() shouldBe BackupEnvelope(isEncrypted = true, passwordHint = "frozen fixture hint")

        val manifest = repository.restoreBackup(open(ENCRYPTED), PASSWORD, restoreHistory = true).getOrThrow()

        manifest.count(BackupSection.RULES) shouldBe 2
        database.backupDao().rules().map { it.id }.toSet() shouldBe setOf("rule-1", "rule-2")
        database.backupDao().webhooks().size shouldBe 3
        database.backupDao().notificationCount() shouldBe 3
    }

    @Test
    fun `encrypted file with a hint rejects a wrong password`() = runBlocking<Unit> {
        repository.inspectBackup(open(ENCRYPTED), "wrong-password").exceptionOrNull().shouldBeInstanceOf<BackupFailure.WrongPasswordOrCorrupt>()
    }

    @Test
    fun `unencrypted file restores without a password`() = runBlocking<Unit> {
        repository.readEnvelope(open(PLAIN)).getOrThrow() shouldBe BackupEnvelope(isEncrypted = false)

        val manifest = repository.restoreBackup(open(PLAIN), password = null, restoreHistory = true).getOrThrow()

        manifest.count(BackupSection.RULES) shouldBe 2
        database.backupDao().rules().map { it.id }.toSet() shouldBe setOf("rule-1", "rule-2")
        database.backupDao().webhooks().size shouldBe 3
        database.backupDao().extractedValueCount() shouldBe 6
    }

    private fun open(name: String) = ByteArrayInputStream(
        checkNotNull(javaClass.classLoader.getResourceAsStream("frozen/backup-v2/$name")) { "missing fixture $name" }.use { it.readBytes() },
    )

    private companion object {
        const val ENCRYPTED = "encrypted-with-hint.notificapp-backup"
        const val PLAIN = "unencrypted.notificapp-backup"
        const val PASSWORD = "frozen-fixture-v2"
    }
}
