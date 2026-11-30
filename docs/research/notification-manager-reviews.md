# Competitive review notes: Android notification managers

These notes inform the [roadmap](../roadmap.md) and [manual QA checklist](../release/manual-qa.md). They are not a commitment to feature parity.

## Sample and limits

Read 40 unique written reviews in the US-English Google Play phone review dialogs: 20 for BuzzKill (September 22–November 25, 2026) and 20 for FilterBox (January 7, 2021–November 9, 2026). Only count the relevance-ranked cards we could verify; scrolling and changing the sort did not yield a verified additional batch.[1][2]

These are paraphrased, self-reported experiences, not reproduced defects or prevalence estimates. Public notes omit reviewer identities, verbatim reviews, screenshots, and the raw dataset. The different date windows and Play ranking make this unsuitable for comparing overall reliability.

## Findings and implications

| What reviewers reported | What Notificapp should do |
| --- | --- |
| BuzzKill users liked suppressing repeated or promotional alerts and using distinct sounds or reminders for important notifications. Others reported missed keywords, intermittent alarms, or reboot issues. One developer reply clarified that comma-separated terms were not interpreted as separate phrases.[1] | **Covered, but validate discoverability and reliability.** Make keyword chips and `ANY`/`ALL` explicit. Prove a real match in dry-run and run the locked-screen and reboot checks on devices. Notificapp already has alarm repeat reminders. |
| FilterBox users valued history and dismissal recall. One reviewer found that submitting a search appeared not to apply until focus changed; another couldn't find a missed notification from a specific app.[2] | **Partly covered; verify.** Test text search combined with the app filter immediately after Dismiss. Being able to read a past notification is different from re-posting it to the system tray; treat recall as a separate candidate, not a launch requirement. |
| A FilterBox reviewer wanted immediate dismissal to win when the same notification also matched a snooze rule.[2] | **Already covered by design.** Test that Dismiss takes precedence and that the suppressed Snooze outcome is visible. |
| FilterBox reviewers reported unexpected filtering and a repeated notification-access prompt. BuzzKill reviewers also reported rules that appeared not to run.[1][2] | **Device verification and diagnostics.** Distinguish missing capture, a captured event that doesn't match on re-test, and a recorded action failure or suppression. Don't infer a cause for an event the app didn't see. |
| FilterBox reviewers reported that AI filtering could admit or hide too much.[2] | Keep the default experience deterministic. Don't prioritize an AI classifier just for parity. |

The product opportunity is the combination of verifiable rules and user-defined typed records, not a claim to be first at exporting notification history or extracting any individual value. Show both workflows: quiet a noisy app and turn a synthetic bank alert into a spending record.

For a broader follow-up, collect verified slices by recency, star rating, and available locale. Dedupe by review ID and classify by job, failure mode, device/OS if stated, and developer response. Keep feature requests, setup confusion, and reports needing reproduction separate.

## Sources

[1] https://play.google.com/store/apps/details?id=com.samruston.buzzkill&pli=1
[2] https://play.google.com/store/apps/details?id=com.catchingnow.np
