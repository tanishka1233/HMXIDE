# Startup Crash Investigation

## Symptom

The previous build (`master`-based fork) could die during application start with no
crash UI. The device shell available here is an unprivileged fake-root shell
(`untrusted_app_27`), so `adb`, `am` and `monkey` are denied and the installed APK
(`com.hmx.ide`) could not be launched or logcat-inspected. The investigation is
therefore source-driven, cross-checked against the known AndroidIDE crash patterns.

## Root causes found on `dev`

### 1. Native library loaded before the crash handler

`IDEApplication` loaded the native Tree-sitter library from its `init` block:

```kotlin
init {
  if (!VMUtils.isJvm() && !isCrashProcess()) {
    TreeSitter.loadLibrary()
  }
}
```

`init` runs during `Application` construction, i.e. before `onCreate()` installs the
`Thread.setDefaultUncaughtExceptionHandler`. If the packaged ABI does not contain a
compatible `libtreesitter.so` (split/ABI mismatch, corrupt download, unsupported
device), the process is killed before any crash reporter, overlay or notification can
run. This matches the “instant close, no UI” reports.

**Fix:** loading moved to `onCreate()`, after `super.onCreate()` and after the crash
handler is installed. The call is wrapped in `try/catch`; failures are logged and
recorded in the notifications panel (`IDENotifications`) so the user sees a real
message instead of a silent death. The rest of the IDE can still start, and the
crash handler remains available for any later failure.

### 2. Unchecked color-scheme version parsing

`IDEColorSchemeProvider.init()` read third-party `scheme.prop` files and did:

```kotlin
val version = props.getProperty(SCHEME_VERSION, "0").toInt()
```

A malformed `scheme.version` (empty string, `1.0`, localized digit, corrupt file)
throws `NumberFormatException` on a background coroutine, surfacing as an
unexplained failure. It is now parsed with `toIntOrNull() ?: 0`, and the existing
`version <= 0` warning handles invalid values.

### 3. Universal APK / ABI completeness

The build logic disables ABI splits and sets `isUniversalApk = true` for the app
module, so the artifact contains all shipped ABIs. This removes the most common cause
of `UnsatisfiedLinkError` for native libraries (installing a split that does not match
the device ABI). The CI artifact is a single universal APK per build type.

### 4. Defensive storage initialisation

`IDEFavorites` and `IDENotifications` treat corrupted SharedPreferences JSON as
“start empty” instead of propagating the exception, and only mutate/save under a
lock. They are initialised early in `IDEApplication.onCreate()` so that notifications
emitted during startup are captured.

## What was not done

- No exception is swallowed to hide a crash: the Tree-sitter failure is logged and
  surfaced, and any later uncaught exception still goes through the existing
  `CrashReport`/`CrashOverlay`/`CrashNotifier` pipeline.
- No `System.exit` or catch-all was added around unrelated initialization.

## How to confirm on a device

1. Install the `HMX-IDE-debug-universal.apk` from the CI run.
2. Start the app.
3. If Tree-sitter cannot load, the app should stay open and the notification panel
   should contain a “Tree-sitter native library failed to load” entry.
4. Any real crash after the handler is installed should show the existing crash
   report UI / notification with a stack trace.
