# :civitai — the Civitai tab (local module)

A self-contained Gradle module holding everything of the Civitai tab: the screen, its route, the navigation
bar descriptor (label and icon), the feed's networking, caching and view model, and its strings. Upstream
(`legal-hkr/comfychair`) never touches this directory, so pulling upstream merges cleanly around it.

## Layout

- `CivitaiTab.kt` — the route (`"civitai"`), the label and icon resources, `NavController.navigateToCivitai()`
- `CivitaiScreen.kt` — the tab's screen: Civitai's public image feed as a staggered grid with sort chips,
  refresh, paging as the grid nears its end, tap-to-open generation data (the prompts, each one tap onto
  the clipboard and, when the app wires its save callback, one tap into the app's prompt library) with the
  way on to civitai.com, and the settings dialog
- `CivitaiImagesViewModel.kt` — the feed's state: the first page, the next page on scroll, a fresh page
  per sort, refresh or settings change, and the error states
- `CivitaiApi.kt` — the feed's one request (civitai.com's public `/api/v1/images`, asking for the images'
  generation metadata with `withMeta=true`; the optional key rides along as a Bearer token) and its JSON;
  images whose uploader shared no metadata are left out of the feed, and the sort chips offer exactly
  the orders the endpoint accepts
- `CivitaiSettings.kt` — the tab's own settings — the optional API key and the NSFW switch — in their
  own prefs file, apart from the app's `AppSettings`
- `CivitaiImageCache.kt` — an in-memory LRU of the cells' images, decoded downsampled; nothing on disk
- `res/` — the tab's strings and icons

## Data

The feed is fetched from `civitai.com` and its images from Civitai's CDN, straight from the device — no
account, nothing personal sent; see `PRIVACY.md`. The settings dialog's API key, when set, rides along
with each feed request as a Bearer token, and the NSFW switch widens the feed from its SFW default (the
API's `nsfw` filter is a ceiling; the switch sends its widest level, `X`). Both settings live in the tab's
own prefs file — the app's "restore defaults" clears `AppSettings` only, so they stay. The CDN resizes on
demand, so cells ask for the width they're shown at instead of pulling originals. The only dependencies
beyond Compose are `okhttp` and `lifecycle-viewmodel-compose`, both already in the shared version catalog.

## The hooks into the app (the only upstream-owned files touched)

1. `app/src/main/java/sh/hnet/comfychair/ui/components/MainNavigationBar.kt` — one `TabItem` block after
   Settings, delimited by `// Civitai tab` marker comments
2. `app/src/main/java/sh/hnet/comfychair/ui/navigation/MainNavHost.kt` — one `composable(CivitaiTab.ROUTE)`
   registration, delimited by the same markers; it wires the tab's save callback to the app's prompt
   library (`rememberSavePromptToLibrary()`)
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

View models, repositories, networking and navigation within the tab belong to this module. The app only
knows `CivitaiScreen()` and `CivitaiTab`. A tab feature that reaches app-owned data — like the prompt
library — comes in as a callback the app wires into the screen (`CivitaiScreen`'s `onSavePrompt`), so the
module stays self-contained and the app's own storage and dialogs stay the app's.
