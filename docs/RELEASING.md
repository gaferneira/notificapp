# Releasing

Notificapp's first release is **F-Droid only**: F-Droid builds from source from the tagged commit. Play Store distribution is deferred (see `docs/roadmap.md`, "Out of scope"); the Play-specific steps below are kept for a later release. F-Droid builds are keyed to tagged versions, and its changelog format is keyed to `versionCode` — both need to exist from the first tagged release onward, since they can't be retrofitted onto history.

## Versioning scheme

The version lives in `version.properties` at the repo root (read by `app/build.gradle.kts` and `.github/workflows/release.yml`). Never edit it by hand for a release; `scripts/release.sh` bumps it.

- `versionCode` is a monotonically increasing integer. It goes up by exactly 1 on every tagged release, forever: never reuse or skip a value. It is stored, never derived from git, so F-Droid's shallow-clone builds produce the same value.
- `versionName` is semver `major.minor.patch` (first release: `1.0.0`).
- Tag format: annotated `v<versionName>` (e.g. `v1.2.0`), on the commit that bumps the version.

## Release checklist

Supporting docs: [F-Droid readiness](release/f-droid.md), [manual device QA](release/manual-qa.md), and, for a later Play release, [Play Console preparation](release/play-store.md) (deferred).

1. **Freeze checks** (all green before anything else): database schema v1 (`app/schemas/**/1.json`, `FrozenStoragePayloadTest`), rule export v1 (`app/src/test/resources/rule-export-v1.json`) and backup v1 (`app/src/test/resources/frozen/backup-v1/`, `FrozenBackupRestoreTest`) and backup container v2 (`frozen/backup-v2/`, `FrozenBackupV2RestoreTest`) fixtures. Run `./gradlew test`.
2. Preview the release: `scripts/release.sh --dry-run [--patch|--minor|--major]` shows the next version, tag and a changelog draft from the `feat`/`fix` commits since the last tag.
3. Optionally pre-write `fastlane/metadata/android/en-US/changelogs/<nextVersionCode>.txt` (plain text, user-facing, max 500 characters, one file per `versionCode`); otherwise the script opens the draft in `$VISUAL`/`$EDITOR` during step 8.
4. Verify the Room migration chain covers every previously-shipped schema version. `DatabaseMigrationTest` is an `androidTest` that needs an emulator and is not run by CI: `./gradlew connectedDebugAndroidTest`. For the first release (schema v1) there is no earlier version to migrate from.
5. Run the full local gate: `./gradlew spotlessApply detekt architectureCheck test assembleDebug`.
6. Build the signed release (`assembleRelease` / `bundleRelease`, see Signing & secrets below).
7. Run the [manual QA checklist](release/manual-qa.md) on the signed, minified build, and clear the [F-Droid](release/f-droid.md) checklist (changelog, screenshots, build recipe). The [Play](release/play-store.md) checklist is deferred until Play distribution is picked up.
8. Run `scripts/release.sh [--patch|--minor|--major]` on an up-to-date, clean `main`. It bumps `version.properties`, writes and validates the changelog, commits `chore(release): v<versionName>` and creates the annotated tag.
9. Confirm the push when the script asks (or push later with the command it prints). The tag triggers `.github/workflows/release.yml` (see Automated release), which creates the GitHub Release.
10. **Upload the signed APK to the GitHub Release** (required while the `UPLOAD_*` CI secrets are not set; see [Publishing the signed APK](#publishing-the-signed-apk-f-droid-reproducible-builds)). Do it as soon as the release exists: F-Droid's update checker picks up the new tag on its own, and its build fails verification if the APK is missing.
11. **First release only (done for v1.0.0)**: versionCode 1 is already in `version.properties`, so it was tagged directly (`git tag -a v1.0.0`) instead of through the script. Also: the "Development Status" section in `CLAUDE.md` was switched from pre-launch to released. From then on [ADR 015](adr/015-database-evolution-policy.md) is mandatory: additive schema changes, `@AutoMigration` or tested `Migration`, no destructive fallback in release builds, and the rule export and backup formats must stay compatible.

## Fastlane metadata

F-Droid reads listing metadata from `fastlane/metadata/android/en-US/`:

```
fastlane/metadata/android/en-US/
├── short_description.txt
├── full_description.txt
├── changelogs/
│   └── <versionCode>.txt
└── images/
```

`short_description.txt`, `full_description.txt` and the phone screenshots (`images/phoneScreenshots/`) were populated for the first F-Droid submission.

## Publishing the signed APK (F-Droid reproducible builds)

F-Droid builds Notificapp from the tag, then compares its build with the APK we signed and attached to the GitHub Release (`Binaries` and `AllowedAPKSigningKeys` in the fdroiddata recipe). If they match byte for byte apart from the signature, F-Droid ships **our** signed APK. So every release needs `notificapp-<versionName>.apk`, signed with the upload keystore, on its GitHub Release.

- **With the `UPLOAD_*` CI secrets set**, `release.yml` builds and uploads it automatically.
- **Without them** (the current setup), build it locally from the tag and upload it:

```bash
V=1.2.0   # the versionName just tagged
git worktree add --detach /tmp/notificapp-v$V v$V
cp local.properties keystore.properties /tmp/notificapp-v$V/
(cd /tmp/notificapp-v$V && ./gradlew --no-build-cache --no-configuration-cache :app:assembleRelease)
rm /tmp/notificapp-v$V/keystore.properties
cp /tmp/notificapp-v$V/app/build/outputs/apk/release/app-release.apk notificapp-$V.apk

# Check the signer: SHA-256 must equal AllowedAPKSigningKeys in the recipe
"$ANDROID_HOME"/build-tools/<latest>/apksigner verify --print-certs notificapp-$V.apk | grep SHA-256

gh release upload v$V notificapp-$V.apk
git worktree remove --force /tmp/notificapp-v$V && rm notificapp-$V.apk
```

Build with **JDK 21** (`java -version`): F-Droid's buildserver uses OpenJDK 21, and a different javac can change the bytecode and break the match. The release build keeps reproducibility-sensitive output off in `app/build.gradle.kts`: no `dependenciesInfo` or `vcsInfo`, and native libraries are never stripped (`jniLibs.keepDebugSymbols`; AGP otherwise strips them only on machines with an NDK installed, and F-Droid's buildserver has none). Don't change these.

If F-Droid reports a mismatch, the build log names the differing files. A fix ships as a new patch release; never move a tag F-Droid has already built.

## Signing & secrets

> The Play service account and the Play deploy job below only matter for Play distribution, which is deferred. The upload keystore matters now: it is the key F-Droid users' installs are signed with.

The release APK/AAB are signed with a single **upload keystore**, provided by you — Notificapp's automation never generates or commits one. Because of F-Droid reproducible builds, this keystore's certificate is the app's signing identity on F-Droid (`AllowedAPKSigningKeys`): losing it means no further updates for existing installs, so keep an offline backup. Google Play's app-signing key (Play App Signing re-signs whatever we upload) is a separate identity.

### 1. Generate an upload keystore (once)

Already done: the Notificapp key exists (certificate SHA-256 `b36630c8…3f2bba`, the `AllowedAPKSigningKeys` value). Never generate a new one for F-Droid releases: a different key breaks updates for every installed user. For reference only, do not commit the output:

```bash
keytool -genkey -v -keystore upload-keystore.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias notificapp-upload
```

Keep `upload-keystore.jks` and its passwords somewhere safe (password manager). It must never be committed — `.gitignore` already excludes `*.jks`, `*.keystore`, and `keystore.properties`.

### 2. Local builds

Create a gitignored `keystore.properties` at the repo root:

```properties
storeFile=/absolute/path/to/upload-keystore.jks
storePassword=...
keyAlias=notificapp-upload
keyPassword=...
```

If this file is absent and the `UPLOAD_*` env vars below aren't set either, `assembleRelease` still configures and builds — just unsigned.

### 3. CI (GitHub Actions) secrets

Base64-encode the keystore and set these **repository secrets** (Settings → Secrets and variables → Actions):

| Secret | Value |
|--------|-------|
| `UPLOAD_KEYSTORE_BASE64` | `base64 -i upload-keystore.jks \| pbcopy` (or equivalent) |
| `UPLOAD_STORE_PASSWORD` | keystore password |
| `UPLOAD_KEY_ALIAS` | `notificapp-upload` (or whatever alias you chose) |
| `UPLOAD_KEY_PASSWORD` | key password |

### 4. Play service account (deferred: Play distribution is not part of the first release)

Play Console → Setup → API access → create a service account with "Release to production, exclude devices, and use Play App Signing" permission (or the internal-testing equivalent) → download its JSON key.

Set it as the `PLAY_SERVICE_ACCOUNT_JSON` repository secret (the raw JSON content). Also set the `ENABLE_PLAY_DEPLOY` repository **variable** to `true` once you want `release.yml` to actually push to Play — until then the Play deploy job is skipped, not failed.

The app must already exist in the Play Console under `dev.gaferneira.notificapp` before the first `supply`/`upload_to_play_store` call — that first creation is always manual.

## Automated release

Once the secrets above are set, cutting a release is:

1. Follow steps 1 to 7 of the release checklist above.
2. Run `scripts/release.sh` and confirm the push.
3. `.github/workflows/release.yml` picks up the tag and:
   - Validates the tag matches `v<versionName>` and that a changelog exists for `versionCode` — fails fast with a clear error otherwise.
   - Runs `spotlessCheck`, `detekt`, `test` as a gate.
   - Builds a signed APK and AAB using the `UPLOAD_*` secrets.
   - Creates a GitHub Release for the tag, attaching the signed APK, with the changelog as the release body.
   - If `ENABLE_PLAY_DEPLOY == 'true'`, builds again and pushes the AAB to the Play **internal** track via fastlane `supply`. Otherwise this step is skipped (no-op), not a failure.

What's still manual: rewriting the changelog draft for users (the script only drafts it from commits), the Room migration check (`connectedDebugAndroidTest`, needs an emulator), and the one-time Play Console app creation (deferred with Play distribution).
