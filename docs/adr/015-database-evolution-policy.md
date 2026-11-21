# ADR 015 – Database Evolution Policy

## Status
Accepted

## Context
The Room database (`AppDatabase`, SQLCipher-encrypted) starts at version 1, and `app/schemas/**/1.json` is the exported baseline schema. Once users have installed data, every schema change needs a migration, and several pitfalls would silently destroy user data: `OnConflictStrategy.REPLACE` cascading deletes into child rows, hard foreign keys wiping execution history, and strict JSON or enum decoding crashing on values written by a different build.

## Decision

1. **Version 1 is the baseline; after the first public release, schema changes are additive** (new tables, columns, indexes). Prefer `@AutoMigration`; otherwise write a `Migration` in `core/data/local/migration/DatabaseMigrations.kt` (`APP_DATABASE_MIGRATIONS`, empty at version 1). Every version bump commits the exported `app/schemas/**/N.json` and adds a case to `DatabaseMigrationTest` (`MigrationTestHelper` through SQLCipher).
2. **No destructive fallback in release builds.** `fallbackToDestructiveMigration` applies only when `BuildConfig.DEBUG` (`DatabaseModule`); a missing migration in a release build must crash loudly, not wipe data. In debug builds Room also recreates the database on a downgrade.
3. **Never `OnConflictStrategy.REPLACE` on tables with `ON DELETE CASCADE` children.** REPLACE is delete plus insert, so it fires cascades. Use `@Upsert`. Leaf tables may opt out with `// replace-ok: reason`; `architectureCheck` rule 11 enforces this.
4. **Execution history is preserved:** `rule_executions` and `extracted_field_values` use `SET NULL` foreign keys plus snapshot columns (for example rule name, app name, capture time), so deleting a rule, field or notification does not erase what already happened.
5. **JSON columns use DTOs** with stable `@SerialName` values and a `"type"` discriminator, decoded tolerantly (`ignoreUnknownKeys`): an unreadable condition becomes a never-matching placeholder (fail closed, so matching never broadens); unknown actions and undecodable fields are skipped; an unknown field type or source falls back to a default; an unknown action outcome is recorded as no outcome. Renaming a `@SerialName` is a breaking change.
6. **Enums are stored by name** with a tolerant fallback for unknown names (never throw on read).
7. **Time:** dates as epoch day, instants as UTC epoch milliseconds.

**Frozen fixtures:** `app/src/test/resources/frozen/backup-v1/` (with `FrozenBackupRestoreTest` and `FrozenStoragePayloadTest`) pins the v1 backup sections and every JSON column payload. They must never be edited or regenerated; a failure means stored data or backups would break, so add a migration or tolerant decode instead.

## Consequences

**Positive:**
- The first post-release migration is a small, tested change, not a design exercise.
- Reads of data from other builds degrade gracefully instead of crashing.
- The REPLACE pitfall is mechanically blocked.

**Negative:**
- Additive-only changes leave dead columns and tables until a deliberate table-rebuild migration.
- Tolerant decoding can hide corrupt data as "skipped", so it is logged where it matters.
- Debug builds wipe the database on a schema change, so migrations are only exercised by the instrumented test.
