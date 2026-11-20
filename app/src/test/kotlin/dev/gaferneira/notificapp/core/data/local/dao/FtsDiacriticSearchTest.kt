package dev.gaferneira.notificapp.core.data.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.entity.ExtractedFieldValueEntity
import dev.gaferneira.notificapp.core.data.local.entity.NotificationEntity
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Full-text search must ignore case and diacritics for non-ASCII text (`unicode61` tokenizer with
 * `remove_diacritics=2`): `codigo` finds `código`, `CÓDIGO` finds `código`, `muller` finds `Müller`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FtsDiacriticSearchTest {

    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun searchNotifications(query: String): List<String> = database.notificationDao().search(FtsQuerySanitizer.toMatchExpression(query)).map { it.id }

    private fun notification(id: String, title: String, content: String) = NotificationEntity(
        id = id,
        packageName = "com.example",
        appName = "Example",
        title = title,
        content = content,
        rawContent = "$title $content",
        timestamp = 1L,
    )

    @Test
    fun `unaccented query finds accented notification text`() = runBlocking<Unit> {
        database.notificationDao().upsert(notification("n1", "Tu código", "es 1234"))

        searchNotifications("codigo") shouldBe listOf("n1")
    }

    @Test
    fun `uppercase accented query finds lowercase accented text`() = runBlocking<Unit> {
        database.notificationDao().upsert(notification("n1", "Tu código", "es 1234"))

        searchNotifications("CÓDIGO") shouldBe listOf("n1")
    }

    @Test
    fun `umlaut text is found by its plain letters`() = runBlocking<Unit> {
        database.notificationDao().upsert(notification("n1", "Müller", "hello"))

        searchNotifications("muller") shouldBe listOf("n1")
    }

    @Test
    fun `extracted values are searched accent and case insensitively`() = runBlocking<Unit> {
        database.openHelper.writableDatabase.execSQL("PRAGMA foreign_keys=OFF")
        database.extractedFieldValueDao().insertAll(
            listOf(
                ExtractedFieldValueEntity(
                    id = "v1",
                    ruleExecutionId = "e1",
                    ruleFieldId = null,
                    fieldName = "Merchant",
                    fieldType = "STRING",
                    valueText = "Café Müller",
                    valueNumber = null,
                    valueEpochDay = null,
                    valueUnit = null,
                ),
            ),
        )

        fun hits(query: String): Int = database.openHelper.readableDatabase.query(
            "SELECT rowid FROM extracted_field_values_fts WHERE extracted_field_values_fts MATCH ?",
            arrayOf(FtsQuerySanitizer.toMatchExpression(query)),
        ).use { it.count }

        hits("cafe") shouldBe 1
        hits("MULLER") shouldBe 1
        hits("CAFÉ") shouldBe 1
    }
}
