# ADR 012 – Local-First Network Policy and Distribution

## Status
Accepted

## Context
The notification-listener permission exposes extremely sensitive data (OTPs, private messages, financial notifications). Notificapp is open-source, local-first notification automation, and its community core (self-hosters, Home Assistant users, privacy-conscious users) judges apps by their permission and network footprint. Quietly adding network access or proprietary dependencies would undermine that trust.

## Decision
1. **All data stays on the device; user-configured webhook delivery is the only network egress.** There is no backend, sync or cloud. Webhooks are opt-in per rule and only ever go to the URL the user configured. `PRIVACY.md` documents every network permission and flow and is updated in the same PR as any change to them.
   - **Test payload:** the "Send test payload" button in the webhook editor (`WebhookTestClient`, `core/network/`) sends only on an explicit tap.
   - **Delivery journal:** a `SEND_WEBHOOK` action enqueues a row in `webhook_deliveries` (SQLCipher-encrypted like every other table) instead of sending inline. A row is deleted on success, so the table only holds unresolved work and is never a history log of egress. Payloads, URLs, headers and credentials are never logged.
   - **Classification:** `WebhookDeliveryClient` maps every outcome to `Delivered` (2xx), `NetworkError` (cannot connect), `ServerError` (5xx, 408, 429, or a timeout after connecting) `ClientError` (other 4xx and configuration errors such as a bad URL or header), or `LocalNetworkDenied` (a LAN host while the Android 17 local-network permission is missing).
   - **Retry policy** (`WebhookDeliveryWorker`): network errors retry on a fixed 15-minute delay with no attempt cap, and sooner when the device's validated network changes (`WebhookRetryTrigger`, driven by a default-network callback in the listener service); they never consume the server-retry budget. Server errors retry on a fixed schedule of 1, 5 and 30 minutes, tracked by the persisted row's `attemptCount`, after which the webhook is marked `UNREACHABLE`. Client errors and a denied local-network permission fail fast and mark the webhook `CONFIG_ERROR`; only a manual retry re-sends a client error, while a denied permission is also retried by the automatic sweeps in case the user grants it. WorkManager's `Result.retry()` is not used.
   - **Sweeps, not polling:** `WebhookRetrySweepWorker` re-enqueues unresolved rows at app start and on a validated network change (automatic mode: only rows waiting for connectivity or the local-network permission), or on the user's explicit "Retry" (manual mode: all unresolved rows). There is no periodic network polling.
   - **WorkManager** is configured in `MyApplication` (`Configuration.Provider` with `HiltWorkerFactory`) and schedules only local work; no third-party service is involved.
   - **Permissions:** `INTERNET` for webhook requests, `ACCESS_NETWORK_STATE` to notice network changes, and `ACCESS_LOCAL_NETWORK` (Android 17+) to reach LAN hosts.
2. **No telemetry, analytics or automatic crash reporting.** A local crash report is written to app-private storage and offered in Settings > About with an explicit Share action; nothing is sent automatically, so sharing is the per-report opt-in.
3. **Proprietary dependencies stay out of the main build.** Any future on-device AI extraction must sit behind an `AiExtractor` abstraction and ship in a separate build flavor, keeping the main flavor F-Droid-compliant.
4. **F-Droid is the primary distribution channel**, which requires a tracker-free, source-buildable main flavor. Play Store distribution is deferred.
5. **Community features avoid in-app network access:** rule templates are bundled in the app (`assets/rules/`), and rules are shared as files or clipboard text through import and export, never fetched.

## Consequences

**Positive:**
- Privacy claims are auditable in the open source.
- F-Droid compliance is designed in.
- Webhook retries need no cloud relay and add no new destination.

**Negative:**
- Without automatic crash reporting, field debugging depends on users sharing the local report and logs.
- Manual rule import has more friction than an in-app gallery.
- Webhook delivery cannot fall back to any relay; retries are device-local.
- A future separate AI flavor would add CI and release complexity.
