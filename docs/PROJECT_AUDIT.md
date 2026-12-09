# Project Audit — HMX IDE (`dev` branch)

## Repository layout

This working tree is a fresh clone of `https://github.com/HMXPANEL/normal-ide.git`,
branch `dev` (`f5dcb97` at the time of the migration). The previous `master`-based
clone was kept aside as `normal-ide.old-master` so none of its patches were lost, and
the GitHub fork `tanishka1233/HMXIDE` now tracks `dev` only.

The `dev` branch is a substantially newer codebase than `master`:

| Area | `master` (discarded) | `dev` (current) |
| --- | --- | --- |
| Kotlin package | `com.itsaky.androidide` | `com.hmx.ide` |
| Editor activity | `EditorActivityKt` | `EditorActivityKt` + `ProjectHandlerActivity` split |
| AI features | none | `com.hmx.ide.ai` (agent, providers, memory) |
| Crash handling | Logcat-only | `CrashReport`, `CrashOverlay`, `CrashNotifier`, isolated `:crash` process |
| Sidebar | Navigation rail + nav graph | File-tree only (rail removed) |
| Project creation | Template wizard only | Template wizard only |
| Native Tree-sitter | loaded in `Application` constructor | loaded in `Application` constructor |

Because of the package rename and the different activity/project architecture, patches
made against `master` cannot be applied mechanically. Only the intent of those changes
was carried over; every file below was re-implemented against `dev`.

## Module map (relevant to this work)

- `core/app` — Android application (`com.hmx.ide`): activities, fragments, actions, editor UI.
- `core/actions` — action registry, `ActionItem`, `SidebarActionItem`, menu filling.
- `core/common` — shared Android helpers, flashbar utilities, environment, templates API glue.
- `core/projects` — project manager and workspace models.
- `core/resources` — shared resources (drawables, strings, themes).
- `utilities/templates-*` — project template engine.
- `editor/*` — Sora editor integration, language servers, colors, Tree-sitter.
- `tooling/*` — Gradle Tooling API client/server.
- `composite-builds/build-logic` — convention plugins, signing, APK/ABI configuration.

## Findings that drove the changes

1. **Sidebar regression:** `EditorSidebarActions.registerActions()` registered only
   `FileTreeSidebarAction`, and the `NavigationRailView` was removed from
   `fragment_editor_sidebar.xml`. Settings/Close-project were moved to the toolbar,
   which removed the Acode-style quick navigation entirely.
2. **Project creation generated scaffolding silently:** the main screen's
   “Create project” button jumped straight to the template list, and the template
   recipe wrote a complete Gradle/Android project. There was no way to create an
   empty folder.
3. **Startup crash risk:** `TreeSitter.loadLibrary()` ran from the `IDEApplication`
   constructor, before `onCreate()` installed the uncaught-exception handler. Any
   ABI/native-library mismatch therefore killed the process before the crash UI
   existed.
4. **Color scheme parsing:** `IDEColorSchemeProvider.init()` used `String.toInt()` on
   the `scheme.version` property. A malformed third-party scheme crashed startup.
5. **CI duplication:** three workflows ran on every `dev` push
   (`build.yml`, `android-build.yml`, `agent-tests.yml`). Two of them assembled APKs,
   duplicating work and producing ambiguous artifacts.

## Non-goals / constraints respected

- No changes to `reference/Acode` (read-only reference) or to
  `HMXPANEL/normal-ide`.
- No force pushes, no committed keystores or secrets.
- HMX/AndroidIDE colors, dark theme, typography and the Sora editor engine are kept.
- Builds are produced by GitHub Actions only; no local APK assembly is performed.

## Verification strategy

Because the shell on the target device is an unprivileged fake-root shell
(`untrusted_app`), the installed APK cannot be launched or inspected. Verification is
therefore:

1. Source-level review of every changed call path.
2. GitHub Actions compilation of both `debug` and `release` variants.
3. Artifact inspection (APK present, non-trivial size) from the workflow run.

See `BUILD_AND_CI_REPORT.md` for the recorded CI results.
