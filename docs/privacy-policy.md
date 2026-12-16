# Hyper Browser Privacy Policy

**Last updated:** 2026

Hyper Browser is a native Android web browser designed to keep your browsing on your device. This policy explains what the app stores and what it does not.

## Summary

- Hyper Browser does **not** create accounts and does **not** collect, sell or share personal information.
- Browsing history, bookmarks, downloads metadata, shortcuts and settings stay on your device.
- There are no analytics SDKs, crash reporters or advertising SDKs inside the app.

## Data stored on your device

- **Settings** (theme, accent color, search engine, homepage, privacy controls, download preferences) are saved locally using Android DataStore.
- **Bookmarks, folders, history, shortcuts and download records** are stored in a local Room database inside the app's private storage.
- **Tabs** (URL and title of open pages) are saved locally so tabs can be restored when you choose "Restore last tabs".
- **Cookies, cache and website storage** are managed by Android System WebView on your device and can be cleared at any time from Settings → Privacy & Security → Clear browsing data.

## Incognito mode

Incognito runs in a separate Android process with its own WebView data directory. Pages visited in Incognito are never written to browsing history, and cookies, cache, form data and website storage created during the session are deleted when you close it. Incognito does not make you anonymous to websites, your employer, your school or your internet provider.

## Downloads

Downloads are handled by Android's DownloadManager and saved to the location you choose (public Downloads folder, app storage, or a folder you select with Android's Storage Access Framework). Hyper Browser does not upload or inspect downloaded files.

## Permissions

- **Internet / network state** — to load web pages and downloads.
- **Camera / microphone** — requested only when a website in the browser asks to use them and you approve the prompt.
- **Location** — requested only when a website asks for your location and you approve the prompt.
- **Notifications** — optional download completion notifications, controlled in Settings.
- **Storage / install packages** — used for downloads, opening files and installing downloaded APKs if you choose to do so.

You can review and clear per-website permission decisions in Settings → Privacy & Security → Website permissions.

## Network requests made by the app

- Websites you visit are loaded directly from their servers (or through your chosen search engine).
- Search suggestions are fetched from the selected search engine (Google, Bing, DuckDuckGo or Brave) as you type when "Search suggestions" is enabled.
- The ad blocker uses a bundled host list on your device. No browsing data is sent to the developer.
- When you open an About link, your browser opens the developer's GitHub repository or other public URL.

## Children

Hyper Browser is not directed at children under 13 and does not knowingly collect information from anyone.

## Changes

If this policy changes, the updated version will be published at this URL with a new date.

## Contact

Questions about privacy: support@hyperbrowser.app
