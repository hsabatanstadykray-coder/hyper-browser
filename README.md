# Hyper Browser

**Fast. Private. Yours.** A complete native Android web browser built with Kotlin, Jetpack Compose and Material 3 — dark neon-purple design, a real WebView engine, downloads, bookmarks, history, incognito mode and a built-in ad blocker.

[![Build Hyper Browser APK](https://github.com/hsabatanstadykray-coder/hyper-browser/actions/workflows/android.yml/badge.svg)](https://github.com/hsabatanstadykray-coder/hyper-browser/actions/workflows/android.yml)

## Download

- **Direct APK:** [HyperBrowser-1.0.1.apk](../../releases/latest/download/HyperBrowser-1.0.1.apk)
- **All releases:** [Releases page](../../releases/latest)

Requires Android 8.0 (API 26) or newer. minSdk 26, targetSdk/compileSdk 35.

## Features

### Home
- Animated splash screen with planet, rocket orbit, neon logo and loading progress.
- Header with app identity, tab counter, settings and Incognito entry.
- Smart address bar: URL detection, search, live suggestions, history suggestions, voice input, paste and clear.
- Editable and reorderable shortcuts (Google, YouTube, Facebook, X, Instagram, TikTok, WhatsApp, Amazon, plus custom sites with brand icons).
- Promo banner with Learn More and dismiss action.
- Quick Access favorites grid populated from bookmarks.

### Browser engine
- Real Android WebView with multi-tab management, favicons, page titles and session persistence.
- Back / forward / reload / stop / home, HTTPS lock indicator, loading progress, editable URL bar with suggestions.
- JavaScript, cookies, third-party cookies, DOM storage, text zoom, desktop site mode, Do Not Track header, Safe Browsing.
- Fullscreen video (custom view) with immersive system bars.
- File upload through the system file picker; camera, microphone and geolocation prompts with per-site decisions persisted.
- External link handling for `mailto:`, `tel:`, `intent:` and app links; unsafe schemes (`file:`, `javascript:`, `content:`, `data:` …) are blocked.
- Long-press context menu for links and images (open, open in new tab, copy, share, download).
- JS alert / confirm / prompt dialogs.
- Downloads via Android DownloadManager with progress, cancel, retryable errors.
- Offline / error / SSL security pages. **SSL certificate errors are never bypassed.**
- Find in page, print, translate, share page, add to home screen.

### Tabs & Incognito
- Tab switcher with active highlight, duplicate, close, close all, recently closed restore.
- Incognito onboarding with clear non-anonymity warning.
- Incognito runs in a dedicated `:incognito` process with `WebView.setDataDirectorySuffix("incognito")`, never writes history, disables downloads/bookmarks editing, blocks screenshots (FLAG_SECURE) and wipes cookies, cache, storage and form data when closed.

### Library & Menu
- **Downloads:** live progress, open/share/cancel/delete, delete all, open folder, custom SAF folder destination.
- **Bookmarks:** folders, search, add/edit/move/delete, folder management.
- **History:** grouped by day, search, delete single, clear last hour / today / last 7 days / all time.
- **Menu (13 actions):** New Tab, New Incognito, Bookmarks, History, Downloads, Share Page, Find in Page, Translate Page, Desktop Site, Add to Home Screen, Print Page, Settings, About.

### Settings (persisted with DataStore)
- General: search engine, suggestions, homepage, startup behavior, full URL, security indicator.
- Appearance: theme (dark / light / system), 5 accent colors, 4 wallpapers, font size, home section toggles, compact toolbar.
- Privacy & Security: JavaScript, cookies, third-party cookies, website storage, Do Not Track, Safe Browsing, pop-ups, Incognito screenshot blocking, website permissions, clear browsing data.
- Ad Blocker: toggle and live blocked counter.
- Notifications: download notifications toggle, system notification settings shortcut.
- Downloads: ask before downloading, Wi-Fi only, location (public / app / custom folder).
- Advanced: hardware acceleration, desktop mode default, WebView engine version, reset settings.

### About
- Animated planet artwork, version 1.0.0, Share / Rate / Contact / Website / Privacy Policy / Terms of Service (configured in `DeveloperConfig.kt`).

## Tech stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose (BOM 2024.12.01), Material 3, Material Icons Extended |
| Engine | Android System WebView |
| Persistence | Room 2.6.1 (bookmarks, history, downloads, shortcuts), DataStore Preferences 1.1.1 (settings) |
| Networking | OkHttp 4.12.0 (favicons) + HttpURLConnection (search suggestions) |
| Downloads | Android DownloadManager + Storage Access Framework (DocumentFile) |
| Build | AGP 8.7.3, Gradle 8.9, JDK 17 |

## Build locally

```bash
# Debug
./gradlew :app:assembleDebug

# Release (debug-signed fallback if no keystore env is provided)
./gradlew :app:assembleRelease

# Signed release
export HB_KEYSTORE_FILE=/path/to/release.jks
export HB_KEYSTORE_PASSWORD=your-store-password
export HB_KEY_ALIAS=hyper
export HB_KEY_PASSWORD=your-key-password
./gradlew :app:assembleRelease
```

Release APKs and the AAB are produced automatically by GitHub Actions (`.github/workflows/android.yml`) and attached to the `v1.0.1` release.

### Signing secrets for CI

Add these repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `HB_KEYSTORE_BASE64` | base64 of the release keystore (`.jks`) |
| `HB_KEYSTORE_PASSWORD` | keystore password |
| `HB_KEY_ALIAS` | key alias (e.g. `hyper`) |
| `HB_KEY_PASSWORD` | key password |

If the keystore secret is absent, CI still builds a debug-signed release APK.

## Project structure

```
app/src/main/java/com/hyperbrowser/app/
├── HyperBrowserApp.kt        Application + AppContainer (DI)
├── MainActivity.kt           Single-activity Compose host + intent handling
├── IncognitoActivity.kt      Isolated :incognito process activity
├── data/                     Room entities, DAOs, database, DataStore prefs, DeveloperConfig
├── manager/                  BrowserTabManager, DownloadManager, Bookmark/History/Shortcut,
│                             WebsitePermissionManager, HyperAdBlocker, IncognitoManager,
│                             SecurityManager, TabSessionStore, FaviconLoader, NotificationHelper
├── ui/                       AppRoot, HomeScreen, BrowserScreen, TabsScreen, DownloadsScreen,
│                             BookmarksScreen, HistoryScreen, MenuScreen, SettingsScreen,
│                             AboutScreen, SplashScreen, Dialogs, Components, PlanetArt, theme
└── util/                     Brand icons, search suggestions, shortcuts, formatters
```

## Developer configuration

Open `app/src/main/java/com/hyperbrowser/app/data/DeveloperConfig.kt` to change the developer name, contact email, website, repository, privacy/terms URLs and store links shown in the About screen.

## Privacy & Terms

- [Privacy Policy](docs/privacy-policy.md)
- [Terms of Service](docs/terms-of-service.md)

## License

[MIT](LICENSE) © 2026 Hyper Browser Team
