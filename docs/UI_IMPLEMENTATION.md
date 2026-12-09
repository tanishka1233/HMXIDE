# UI Implementation — Editor Sidebar

## Overview

The editor sidebar is again an Acode-style rail on the left edge of the drawer
content. Selecting a rail item navigates the existing `NavHostFragment` to the
panel's fragment. The rail is built from the same `ActionsRegistry` that feeds the
old sidebar, so actions remain the single source of truth.

## Layout

`core/app/src/main/res/layout/fragment_editor_sidebar.xml`

- `NavigationRailView` (`@id/navigation`), `56dp` wide, `labelVisibilityMode="unlabeled"`,
  `menuGravity="bottom"`, header = existing launcher badge, rounded on the right.
- `MaterialTextView` (`@id/title`) showing the active panel label.
- `FragmentContainerView` (`@id/fragment_container`) hosting the nav graph.

`EditorSidebarFragment.onApplyWindowInsets()` keeps applying status-bar inset to the
title/rail and navigation-bar inset to the content container, so the rail never
overlaps system bars.

## Actions and destinations

`core/app/src/main/java/com/hmx/ide/utils/EditorSidebarActions.kt`

Registered at `ActionItem.Location.EDITOR_SIDEBAR`, in order:

| Order | Action | Route | Fragment |
| --- | --- | --- | --- |
| 0 | `FileTreeSidebarAction` | `ide.editor.sidebar.fileTree` | `FileTreeFragment` |
| 1 | `SearchFilesSidebarAction` | `ide.editor.sidebar.searchFiles` | `SidebarSearchFragment` |
| 2 | `PluginsSidebarAction` | `ide.editor.sidebar.plugins` | `SidebarPluginsFragment` |
| 3 | `NotificationsSidebarAction` | `ide.editor.sidebar.notifications` | `SidebarNotificationsFragment` |
| 4 | `FavoritesSidebarAction` | `ide.editor.sidebar.favorites` | `SidebarFavoritesFragment` |

`registry.fillMenu()` populates the rail; the menu item id is `action.id.hashCode()`,
which is also the navigation destination id. A destination-changed listener keeps the
checked state and title in sync. File tree remains the start destination.

## Panels

### Search — `SidebarSearchFragment`

- Debounced (250 ms) search while typing, cancelling the previous job.
- Case-sensitive, whole-word and regex toggles.
- Uses `ProjectSearchEngine`, a coroutine/IO searcher that works on plain folders
  (no Gradle sync required). It skips VCS/build/binary directories and caps results.
- Results are rendered with the existing `SearchListAdapter`, grouped per file.
- Tapping a result calls `IEditorHandler.openFileAndSelect(file, range)` and closes
  the drawer.

### Favorites — `SidebarFavoritesFragment`

- Persisted in `IDEFavorites` (`SharedPreferences`), newest first.
- Tapping opens the file; long-pressing removes it and shows a confirmation.
- Files are added from the file-tree context menu via `ToggleFavoriteAction`
  (“Add to favorites” / “Remove from favorites”).
- Deleted files are filtered out when the list is read.

### Notifications — `SidebarNotificationsFragment`

- Backed by `IDENotifications`, persisted and capped at 100 entries.
- `FlashbarActivityUtils` records every success/error/info message, so the panel
  reflects real IDE events (build results, clone failures, save errors, …).
- Clear button empties the store; empty state explains what appears here.
- Crash/startup failures (for example a missing Tree-sitter `.so`) are recorded too.

### Plugins — `SidebarPluginsFragment`

- HMX IDE has no runtime plugin loader; the panel therefore lists the capabilities
  compiled into this build (Java, Kotlin, XML, Tree-sitter, Gradle, Git, editor,
  templates).
- Searchable, with an explanatory footer that is explicit about this being a
  capability list rather than an app store.

## Favorites entry point

`ToggleFavoriteAction` is registered at `EDITOR_FILE_TREE` in
`EditorActivityActions`. `BaseFileTreeAction.prepare()` verifies the file/tree data,
then the action updates its label and icon depending on current state. Executing it
toggles `IDEFavorites` and shows a flashbar message (which also lands in the
notifications panel).

## Theming

- No new color literals were introduced; everything uses existing Material 3 roles
  (`colorSurfaceContainer`, `colorOnSurfaceVariant`, `colorPrimary`, `colorError`).
- Existing vector icon set is reused where possible; only `ic_star`,
  `ic_star_border`, `ic_extension` and `ic_check_circle` were added, in the same
  24dp Material style as the rest of `core/resources`.
- Rail labels are hidden to preserve editor width; the panel title is shown above
  the content, matching the previous HMX behaviour and Acode's compact rail.

## Accessibility / usability

- Rail items carry content descriptions from the action labels.
- Every panel has an explicit empty state.
- Touch targets follow Material defaults (rail items are 56dp wide; list rows are
  at least 56dp tall).
- Search is cancellable and never blocks the UI thread.
