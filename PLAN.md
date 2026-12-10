# Plan — AnymeX: Anime & Manga Tracker (Android)

App name: **AnymeX** · package ID `com.anymex.app` · OAuth redirect `anymex://auth`

MAL Client ID lives in `local.properties` as `MAL_CLIENT_ID` and in the GitHub repo secret `MAL_CLIENT_ID`. Never committed.

## Goal
A tracker with zero clutter. The most common action — "+1 episode/chapter" — is one tap.
If a piece of information doesn't help you track, it isn't shown. Simple, elegant UI/UX.

## Decisions
| Topic | Choice |
|---|---|
| Platform | Android, Kotlin + Jetpack Compose, Material 3 |
| Data source | MyAnimeList API v2 (search + details), needs MAL_CLIENT_ID |
| Account | MAL login (OAuth2 + PKCE, redirect URI anymex://auth), required — the list lives on MAL |
| Storage | Room as offline cache; edits saved locally first, then synced to MAL |
| Themes | Light, AMOLED black (System follows the phone: light → Light, dark → AMOLED) |
| Testers | Me + 1 friend, APK via GitHub Releases |

## Screens (only 4)
1. Library — Anime/Manga toggle, status chips (Watching, Planned, Completed, Dropped).
   Row = cover, title, progress "7 / 12", +1 button. Nothing else.
2. Search — type, results, tap to add.
3. Details — cover, synopsis, episode/chapter count, your status, score, progress.
4. Settings — theme, default tab, MAL account/logout, version, send feedback.

## Deliberately excluded
News, forums, social feeds, recommendation walls, badges, ads, staff/studio dumps.

## Phases (one commit each)
1. Project setup, themes (light/AMOLED), navigation, GitHub Actions CI that builds a signed APK
2. MAL login (OAuth2 PKCE, token refresh) + pull my anime/manga list into Room
3. Library with one-tap +1 and status filters; offline edits queued and pushed to MAL (WorkManager)
4. Search + add to list; Details screen + editing (status, score, progress)
5. Settings polish (theme, logout, version), feedback button, GitHub Release on tag

## Beta setup
- Each tester logs in with their own MAL account.
- One signing key stored as GitHub secrets, so updates install over the old app with no data loss.
- Repo secrets: MAL_CLIENT_ID, KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD.
- Version shown in Settings; the feedback button pre-fills app version + device model.
