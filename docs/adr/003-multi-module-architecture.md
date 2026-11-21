# ADR 003 – Single Module with Module-Shaped Packages

## Status
Accepted

## Context
Multi-module Gradle projects bring parallel builds and enforced boundaries, but also configuration, convention-plugin and cross-module navigation costs. Notificapp is developed by a small team where iteration speed matters more than build parallelism, so module boundaries drawn up front risk being wrong.

## Decision
Ship a **single `:app` module** and organize packages as if modules already existed, so a later split is mechanical:

- **`core/*`**: shared infrastructure: `backup`, `common`, `crash`, `data`, `di`, `extraction`, `network`, `notification` (with `action/`), `rulesharing`, `ui`.
- **`domain/`**: pure Kotlin: `action`, `model`, `network`, `repository`.
- **`features/*`**: one self-contained package per feature (`alarm`, `appselection`, `backup`, `databrowser`, `home`, `inbox`, `insights`, `notification`, `notificationdetail`, `onboarding`, `ruledetails`, `ruleeditor`, `rules`, `ruletemplates`, `settings`, `webhook`), with `contract/`, `ui/` and `viewmodel/` sub-packages. `features/notification` is the Android boundary (listener service, raw notification reader).
- **Dependency rules** mirror future module boundaries and are checked by `./gradlew architectureCheck`: features depend on `domain`, `core/ui` and pure-Kotlin `core/*` services; `core/data` implements `domain/repository`; `core/extraction` and `domain/**` are pure Kotlin; `core/**` never imports `features/**` (except the `core/di` composition root); no cycles and no cross-feature dependencies.

If the project outgrows one module, the likely split is roughly one module per package (`:core:*`, `:feature:*`), with `:core:extraction` first. Triggers to revisit: painful build times, a second contributor team, or wanting the extraction engine as a standalone library.

## Consequences

**Positive:**
- No module-configuration overhead.
- Feature-first packaging keeps reshaping or deleting a screen a directory-level change.
- Enforced package rules keep later modularization low-risk.

**Negative:**
- Boundaries are checked by a build rule rather than the compiler.
- No incremental-build gains from modularization.
- All unit tests share one `app/src/test` source set.
