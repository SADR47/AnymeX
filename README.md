# AnymeX

**A clean, fast anime & manga tracker for Android, built on your MyAnimeList account.**

No feeds, no ads, no clutter. Just your list, one tap to log an episode, and everything synced to MyAnimeList.

<p align="center">
  <img src="docs/title-page.png" width="270" alt="Title page" />
  &nbsp;&nbsp;
  <img src="docs/search.png" width="270" alt="Search" />
</p>

## Download

**[⬇ Get the latest APK](https://github.com/SADR47/AnymeX/releases/latest)**: download `AnymeX-x.y.z.apk` under *Assets*.

1. Open the downloaded file on your phone.
2. If Android asks, allow your browser or file manager to **install unknown apps**.
3. Open AnymeX and **log in with MyAnimeList**.

Updates install over the old version; your list lives on MyAnimeList, so nothing is lost.

Requires Android 8.0 or newer.

## Features

- **Your list, MAL-style**: Watching, Completed, On hold, Dropped and Planned, swipe between them.
- **One-tap +1** with Undo, right on the list.
- **Full editor**: status, progress and score (MAL's 1–10 scale), or remove a title.
- **Title pages**: score, rank, genres, studio or author, and the full synopsis.
- **Search** anime and manga separately, with recent searches and what's airing now.
- **Works offline**: changes are saved on your phone and sync when you're back online.
- **AMOLED black**, light, or match your phone.

## Privacy

AnymeX talks only to MyAnimeList. You log in on MyAnimeList's own page; the app never sees your password.
Nothing is collected or sent anywhere else.

## Feedback

Settings → **Send feedback** (it adds your app version and phone model), or [open an issue](https://github.com/SADR47/AnymeX/issues).

---

<details>
<summary>For developers</summary>

### Build locally
Open in Android Studio, or with Gradle 8.11.1: `gradle :app:assembleDebug`.

Create your own MAL API client (type *Android*, redirect `anymex://auth`) and put its ID in `local.properties` (never committed):
```
MAL_CLIENT_ID=...
```

### CI and releases
`.github/workflows/build.yml` builds on every push. With the signing secrets set
(`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `MAL_CLIENT_ID`) it produces a signed release APK.
Pushing a tag like `v0.3.0` publishes a GitHub Release with the APK attached.

See [PLAN.md](PLAN.md) for the roadmap.
</details>
