# Build and CI Report

## Workflow

`.github/workflows/build.yml` is the single APK workflow:

- Triggers: push to `dev`, pull requests to `dev`, manual dispatch.
- `concurrency` cancels superseded runs on the same ref.
- Matrix: `debug` and `release`.
- JDK 17 (Temurin), Android SDK via `android-actions/setup-android` (platform-tools
  only — the obsolete `tools` package is intentionally not requested).
- Checkout uses `submodules: recursive`, which is required because
  `composite-builds/external/logback-android` is a git submodule.
- Gradle caches (`~/.gradle/caches`, `~/.gradle/wrapper`) are restored.
- A real keystore is generated at `build/signing/signing-key.jks` plus the debug
  keystore in `~/.android`, avoiding AGP’s BouncyCastle-crashing keystore generation.
- `IDE_SIGNING_*` secrets are passed through; when absent, the signing plugin falls
  back to the debug key so forks still produce release APKs.
- APKs are copied to `out/HMX-IDE-<type>-universal.apk` and uploaded as
  `HMX-IDE-<type>-apk`. Release mappings and failure reports are uploaded too.
- `.github/workflows/android-build.yml` was removed: it duplicated APK assembly on
  every `dev` push. `agent-tests.yml` remains and only runs tests.

Build command:

```bash
./gradlew :core:app:assembleDebug   # debug job
./gradlew :core:app:assembleRelease # release job
```

## Results

| Run | Commit | Debug APK | Release APK | Notes |
| --- | --- | --- | --- | --- |
| _pending_ | _pending_ | _pending_ | _pending_ | First run of the consolidated workflow. |

The baseline `android-build` run on upstream `dev` (`f5dcb97`) succeeded before these
changes, confirming that the toolchain, SDK setup and signing workaround are valid.

## Artifacts

Expected artifact names:

- `HMX-IDE-debug-apk/HMX-IDE-debug-universal.apk`
- `HMX-IDE-release-apk/HMX-IDE-release-universal.apk`
- `release-mappings/` (release job only)
- `build-reports-<type>/` (only on failure)

## Security notes

- No keystore, signing password or personal token is committed.
- Workflow logs never echo secret values; signing material is generated locally in the
  runner or downloaded by the existing signing plugin from `IDE_SIGNING_URL`.
- Fork builds without secrets produce a debug-signed release APK; this is intentional
  and documented by the signing plugin warning.

## Known environment warnings

- `actions/setup-java@v4` and older Node 20-based actions emit deprecation warnings.
  They do not fail the build. Upgrading them is a separate maintenance change.
- The Android emulator/connected-test jobs from upstream `build.yml` are intentionally
  not part of this workflow; this workflow’s contract is “produce Debug and Release
  APKs”.
