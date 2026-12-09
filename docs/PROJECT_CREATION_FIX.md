# Project Creation Fix

## Problem

On `dev`, the main screen's **Create project** action called
`viewModel.setScreen(SCREEN_TEMPLATE_LIST)`. The template recipe then wrote a full
Gradle/Android project (`.gradle`, `app/`, `gradle/`, wrappers, manifests, sources)
into the chosen folder. Users who only wanted an empty workspace could not get one,
and the generated scaffolding was frequently unwanted or wrong for non-Android work.

## New behaviour

`MainFragment` now distinguishes two explicit actions:

1. **Create project** (`ACTION_CREATE_PROJECT`) — asks for a folder name and creates
   an **empty directory** under `Environment.PROJECTS_DIR`. No files are written.
   The folder is opened immediately in the editor.
2. **Create from template** (`ACTION_TEMPLATE_PROJECT`) — the old template wizard,
   now opt-in. It still generates the Android scaffolding, but only when the user
   explicitly chooses a template.

## Implementation

- `MainScreenAction` gains `ACTION_TEMPLATE_PROJECT` and a “Create from template”
  entry; `create project` is listed first.
- `MainFragment.showCreateProject()` inflates `LayoutDialogTextInputBinding`, validates
  the name, and calls `createProjectFolder()`.
- Validation rejects blank names, `.`/`..`, path separators and Windows-reserved
  characters, and refuses to reuse an existing folder.
- `createProjectFolder()` uses `mkdirs()` (or accepts an already existing directory),
  reports failure through the normal flashbar path, registers the path in
  `GeneralPreferences.recentProjects`, and opens the project.
- `showCreateFromTemplate()` only changes the screen to the template list.

## Files touched

- `core/app/src/main/java/com/hmx/ide/models/MainScreenAction.kt`
- `core/app/src/main/java/com/hmx/ide/fragments/MainFragment.kt`
- `core/resources/src/main/res/values/strings.xml` (new dialog/validation strings)

## Notes

- `PROJECTS_DIR` (external storage `AndroidIDEProjects`) and the `.androidide_root`
  marker are unrelated to scaffolding; the marker is still written by the project
  manager when a folder is opened, and is not part of the template recipe.
- The clone-repository flow is unchanged.
- Template creation remains available, including the “project already exists”
  rename dialog.
