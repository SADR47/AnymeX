# AnymeX

A zero-clutter anime & manga tracker for Android, backed by MyAnimeList. See [PLAN.md](PLAN.md).

## Build locally
Open in Android Studio (it uses `gradle/wrapper/gradle-wrapper.properties`), or with Gradle 8.11.1 installed:
`gradle :app:assembleDebug`.

Put your MAL client ID in `local.properties` (never committed):
```
MAL_CLIENT_ID=...
```

## CI
`.github/workflows/build.yml` builds on every push. With the signing secrets set
(`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) it produces a signed release APK;
without them it falls back to a debug APK. The APK is attached to the run as an artifact.

Make a signing key once (keep the .jks and passwords safe; losing them means testers must reinstall):
```
keytool -genkeypair -v -keystore anymex-release.jks -alias anymex -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 anymex-release.jks   # value for KEYSTORE_BASE64
```

## Releasing a version for testers
Tag a commit and push the tag; CI builds the signed APK and attaches it to a GitHub Release:
```
git tag v0.2.0
git push origin v0.2.0
```
Testers download `AnymeX-0.2.0.apk` from the Releases page. The repo is private, so each tester needs access to it (or make the repo public).
