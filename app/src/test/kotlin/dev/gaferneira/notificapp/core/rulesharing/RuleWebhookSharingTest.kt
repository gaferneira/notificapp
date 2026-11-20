package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.core.rulesharing.RuleJsonCodec.withFreshIdentityForImport
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.HttpMethod
import dev.gaferneira.notificapp.domain.model.WEBHOOK_ID_KEY
import dev.gaferneira.notificapp.domain.model.WEBHOOK_REF_KEY
import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.domain.model.WebhookAuth
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestRule
import dev.gaferneira.notificapp.testutil.fakes.FakeWebhookRepository
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class RuleWebhookSharingTest {

    private val secrets = listOf("bearer-secret", "api-key-secret", "header-secret", "query-secret")

    private val bearerWebhook = Webhook(
        id = "db-1",
        name = "Ops",
        url = "https://hooks.example.com/ops",
        headers = mapOf("X-Env" to "header-secret"),
        auth = WebhookAuth.BearerToken("bearer-secret"),
        queryParams = mapOf("key" to "query-secret"),
    )
    private val apiKeyWebhook = Webhook(
        id = "db-2",
        name = "Metrics",
        url = "https://metrics.example.com/in",
        auth = WebhookAuth.ApiKeyHeader(headerName = "X-Api", value = "api-key-secret"),
        method = HttpMethod.PUT,
    )

    private fun webhookAction(webhookId: String, id: String = "wa-${webhookId.removePrefix("db-")}") = createTestAction(id = id, type = ActionType.SEND_WEBHOOK, config = mapOf(WEBHOOK_ID_KEY to webhookId))

    private val rule1 = createTestRule(id = "r1", name = "One", actions = listOf(webhookAction("db-1")))
    private val rule2 = createTestRule(id = "r2", name = "Two", actions = listOf(webhookAction("db-1"), webhookAction("db-2")))

    private fun encoded() = RuleJsonCodec.encode(listOf(rule1, rule2), listOf(bearerWebhook, apiKeyWebhook))

    @Test
    fun `round trip keeps every rule and gives each used webhook one needs-setup requirement`() {
        // When: encoding two rules sharing a webhook and decoding the file back
        val file = RuleJsonCodec.decode(encoded()).getOrThrow()

        // Then: both rules survive and the two webhooks come back once each, redacted
        file.rules.map { it.rule.name } shouldBe listOf("One", "Two")
        file.webhooks shouldHaveSize 2
        file.webhooks.forEach { it.webhook.needsSetup shouldBe true }
        val bearer = file.webhooks.first { it.webhook.name == "Ops" }.webhook
        bearer.auth shouldBe WebhookAuth.BearerToken("")
        bearer.headers shouldBe mapOf("X-Env" to "<REDACTED>")
        bearer.queryParams shouldBe mapOf("key" to "<REDACTED>")
        val apiKey = file.webhooks.first { it.webhook.name == "Metrics" }.webhook
        apiKey.auth shouldBe WebhookAuth.ApiKeyHeader(headerName = "X-Api", value = "")
        apiKey.method shouldBe HttpMethod.PUT
    }

    @Test
    fun `actions reference the webhook by file-local ref and never by database id`() {
        // When: decoding
        val file = RuleJsonCodec.decode(encoded()).getOrThrow()

        // Then: both rules' actions point at refs defined by the file; no db id remains
        val refs = file.webhooks.map { it.ref }.toSet()
        file.rules.flatMap { it.rule.actions }.forEach { action ->
            refs shouldContain action.config.getValue(WEBHOOK_REF_KEY)
            action.config.containsKey(WEBHOOK_ID_KEY) shouldBe false
        }
        encoded() shouldNotContain "db-1"
        encoded() shouldNotContain "db-2"
    }

    @Test
    fun `no secret appears anywhere in the encoded output`() {
        // When: encoding webhooks that hold an auth value, a secret header and a secret query value
        val output = encoded()

        // Then: none of the secrets is present, but the names are
        secrets.forEach { output shouldNotContain it }
        output shouldContain "X-Env"
        output shouldContain "X-Api"
    }

    @Test
    fun `webhooks that no rule uses are not exported`() {
        // When: exporting a rule that uses only one of two known webhooks
        val output = RuleJsonCodec.encode(listOf(rule1), listOf(bearerWebhook, apiKeyWebhook))

        // Then: the unused one is left out
        RuleJsonCodec.decode(output).getOrThrow().webhooks.map { it.webhook.name } shouldBe listOf("Ops")
    }

    @Test
    fun `decode fails with a dangling webhook ref`() {
        // Given: a file whose webhook definition no longer matches the action's ref
        val tampered = encoded().replace("\"ref\": \"webhook-1\"", "\"ref\": \"elsewhere\"")

        // When / Then
        RuleJsonCodec.decode(tampered).exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.DanglingWebhookRef>()
    }

    @Test
    fun `decode fails when the format marker is missing or different`() {
        val missing = encoded().replace("\"format\": \"notificapp-rules\",", "")
        val other = encoded().replace("notificapp-rules", "something-else")

        RuleJsonCodec.decode(missing).exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.WrongFormat>()
        RuleJsonCodec.decode(other).exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.WrongFormat>()
        RuleJsonCodec.decode("[1, 2]").exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.InvalidFile>()
    }

    @Test
    fun `decode fails for an invalid webhook url`() {
        val tampered = encoded().replace("https://hooks.example.com/ops", "not a url")

        RuleJsonCodec.decode(tampered).exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.InvalidWebhook>()
    }

    @Test
    fun `an exported file reports a webhook action without an exported webhook as target-less`() {
        // When: exporting a rule whose webhook isn't supplied
        val file = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(rule1), emptyList())).getOrThrow()

        // Then: the file still imports, the action just has no target (the executor skips it)
        file.webhooks shouldBe emptyList()
        file.single().rule.actions.single().config shouldBe emptyMap()
        file.single().rule.actions.single().isEnabled shouldBe false
    }

    // --- RuleImportResolver ---

    private fun fileRules(file: RuleFileImport) = file.rules.map { it.rule.withFreshIdentityForImport() }

    @Test
    fun `resolver creates a needs-setup webhook and points the rule action at it`() = runTest {
        // Given: no local webhooks
        val repository = FakeWebhookRepository()
        val file = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(rule1), listOf(bearerWebhook))).getOrThrow()

        // When: resolving the import
        val resolved = RuleImportResolver(repository).resolve(fileRules(file), file.webhooks).getOrThrow()

        // Then: one needs-setup webhook was created and the action targets it
        val created = repository.currentWebhooks().single()
        created.needsSetup shouldBe true
        resolved.webhooksNeedingSetup shouldBe 1
        resolved.rules.single().actions.single().config shouldBe mapOf(WEBHOOK_ID_KEY to created.id)
    }

    @Test
    fun `resolver reuses an existing webhook with the same url and method`() = runTest {
        // Given: the device already has a configured webhook for that URL and method
        val existing = bearerWebhook.copy(id = "local-1", headers = emptyMap(), auth = WebhookAuth.BearerToken("mine"))
        val repository = FakeWebhookRepository(listOf(existing))
        val file = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(rule1, rule2), listOf(bearerWebhook, apiKeyWebhook))).getOrThrow()

        // When: resolving
        val resolved = RuleImportResolver(repository).resolve(fileRules(file), file.webhooks).getOrThrow()

        // Then: the existing one is reused untouched, only the missing one is created, and only it needs setup
        repository.currentWebhooks() shouldHaveSize 2
        repository.currentWebhooks().first { it.id == "local-1" } shouldBe existing
        resolved.webhooksNeedingSetup shouldBe 1
        resolved.rules.first().actions.single().config shouldBe mapOf(WEBHOOK_ID_KEY to "local-1")
    }

    @Test
    fun `resolver does not reuse a webhook with the same url but a different method`() = runTest {
        // Given: a local GET webhook on the same URL
        val repository = FakeWebhookRepository(listOf(bearerWebhook.copy(id = "local-get", method = HttpMethod.GET)))
        val file = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(rule1), listOf(bearerWebhook))).getOrThrow()

        // When: resolving a POST webhook
        RuleImportResolver(repository).resolve(fileRules(file), file.webhooks).getOrThrow()

        // Then: a second webhook is created
        repository.currentWebhooks() shouldHaveSize 2
    }

    @Test
    fun `importing the same file twice reuses the webhook created the first time`() = runTest {
        // Given: a file imported once already
        val repository = FakeWebhookRepository()
        val file = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(rule1), listOf(bearerWebhook))).getOrThrow()
        RuleImportResolver(repository).resolve(fileRules(file), file.webhooks).getOrThrow()

        // When: importing it again (fresh decode, as a new import would)
        val again = RuleJsonCodec.decode(RuleJsonCodec.encode(listOf(rule1), listOf(bearerWebhook))).getOrThrow()
        val resolved = RuleImportResolver(repository).resolve(fileRules(again), again.webhooks).getOrThrow()

        // Then: still a single webhook, still reported as needing setup
        repository.currentWebhooks() shouldHaveSize 1
        resolved.webhooksNeedingSetup shouldBe 1
    }
}
