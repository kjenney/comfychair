# :civitai — the Civitai tab (local module)

A self-contained Gradle module holding everything of the Civitai tab: the screen, its route, the navigation
bar descriptor (label and icon) and its strings. Upstream (`legal-hkr/comfychair`) never touches this
directory, so pulling upstream merges cleanly around it.

## Layout

- `CivitaiTab.kt` — the route (`"civitai"`), the label and icon resources, `NavController.navigateToCivitai()`
- `CivitaiScreen.kt` — the tab's screen (placeholder for now)
- `res/` — the tab's strings and icon

## The hooks into the app (the only upstream-owned files touched)

1. `app/src/main/java/sh/hnet/comfychair/ui/components/MainNavigationBar.kt` — one `TabItem` block after
   Settings, delimited by `// Civitai tab` marker comments
2. `app/src/main/java/sh/hnet/comfychair/ui/navigation/MainNavHost.kt` — one `composable(CivitaiTab.ROUTE)`
   registration, delimited by the same markers
3. Build wiring, one line each: `include(":civitai")` in `settings.gradle.kts`,
   `implementation(project(":civitai"))` in `app/build.gradle.kts`, and the `android-library` plugin alias in
   the root `build.gradle.kts` and `gradle/libs.versions.toml`

## Updating from upstream

```sh
git fetch upstream
git merge upstream/main
```

Conflicts, if any, are limited to the marked hook blocks (upstream rarely edits those exact lines); the
module itself and everything under `civitai/` merges without conflict. After a conflicting merge, keep the
marked blocks — they are the whole integration.

## Growing the tab

Replace `CivitaiScreen.kt`'s body; view models, repositories, networking and navigation within the tab
belong to this module. The app only knows `CivitaiScreen()` and `CivitaiTab`.