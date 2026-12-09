# Acode Reference Analysis

Reference checkout: `/storage/emulated/0/AIProjects/HMXIDE/reference/Acode` (read-only).

## What Acode does

Acode is a Cordova-based code editor. Its left sidebar is a narrow, always-visible
icon rail. Each icon selects a panel and the panel content slides in next to the
rail. The rail is the primary navigation surface; there is no drawer for the main
tools. The sidebar groups are, in order:

1. **Files** — project tree.
2. **Search** — project-wide search with case/whole-word/regex options and grouped results.
3. **Plugins** — installed extensions/capabilities.
4. **Notifications / problems** — messages produced by the editor.
5. **Favorites / open files** — user-pinned entries.

Interaction details worth keeping:

- One tap on a rail icon switches the panel without leaving the editor.
- The active rail item is visibly selected.
- Search results are grouped per file; tapping a result opens the file at the match.
- Panels have an explicit empty state instead of blank space.
- Rail labels are hidden to keep it narrow; icons are the primary affordance.

## What does not transfer

- Acode's blue brand color, typography, web layout and DOM structure are **not**
  copied. HMX IDE keeps its existing Material 3 color roles, dark-first palette and
  Sora editor.
- Acode plugins are JavaScript extensions. AndroidIDE/HMX IDE has no runtime plugin
  loader; its “plugins” are compiled-in modules. The panel therefore reports the
  capabilities actually present in the build instead of pretending to install code.
- Acode's file system access is Cordova-based. HMX IDE uses the existing
  `IProjectManager` and Java `File` APIs.

## Mapping to HMX IDE

| Acode rail item | HMX IDE implementation |
| --- | --- |
| Files | `FileTreeSidebarAction` → existing `FileTreeFragment` |
| Search | `SearchFilesSidebarAction` → `SidebarSearchFragment` + `ProjectSearchEngine` |
| Plugins | `PluginsSidebarAction` → `SidebarPluginsFragment` (real compiled capabilities) |
| Notifications | `NotificationsSidebarAction` → `SidebarNotificationsFragment` + `IDENotifications` |
| Favorites | `FavoritesSidebarAction` → `SidebarFavoritesFragment` + `IDEFavorites` |

The rail is implemented with `NavigationRailView` and the existing
`ActionsRegistry`/navigation graph, so further panels only need a new
`SidebarActionItem`; no layout surgery is required.

## Visual decisions

- Rail width `56dp`, unlabeled, menu gravity bottom, launcher header — matching the
  density of the old HMX rail and Acode's compact rail.
- Rail background uses the existing surface container role and is rounded on the
  right through `MaterialShapeDrawable`.
- Panel content reuses the app's Material 3 text appearances and color roles.
- No new gradients, glass effects or oversized cards were introduced.
