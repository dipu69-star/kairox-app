# KaiRox

KaiRox is an anime streaming app for Android: a real catalog with Continue
Watching, episode downloads, a community with posts/polls/matchups/tier
lists, watch-together rooms, a points wallet & shop, and the Kai support
assistant — all backed by Firebase (project `kairox-782bb`).

Version 2.0.0 is a fresh start: the app is built 100% on the AnimeX theme
(sky blue `#38BDF8` + white, pill navigation, Splash → Welcome →
Login/Register → Main phase flow) with the real KaiRox backend wired into
that architecture. Auth state lives in the single app-state holder, so
signing in or out never rebuilds the navigation shell.

## Build

CI (`.github/workflows/build-apk.yml`) builds the debug APK on every push
to `main`:

- JDK 17, Android SDK `platforms;android-36` + `build-tools;36.0.0`
- Gradle 9.3.1
- The debug build is signed with the shared KaiRox debug keystore, restored
  from the `DEBUG_KEYSTORE_B64` Actions secret to `debug.keystore` in the
  repo root (see the `debugConfig` signing config in `app/build.gradle.kts`).
  Its signer SHA-1 is `5e63bf4d352b4e65b6d9cbd21508c9205811ee88`, the
  certificate registered in Firebase for Google Sign-In.

Locally: `./gradlew :app:assembleDebug` with a `debug.keystore` in the repo
root, or run `typecheck.sh` for a fast kotlinc type-check of the sources.

## Layout

- `app/src/main/java/io/github/dipu69_star/kairox/` — all sources
  - `MainActivity.kt` — phase machine + shell (pill nav, Need Help pill,
    update gate, admin block gate)
  - `ui/AppState.kt` — the single state holder: auth, catalog, library,
    community, chat, rooms, wallet, support, update check
  - `ui/screens/` — the theme screens, wired to real data
  - `data/model/` — Firestore document models
  - `data/remote/` — repositories (catalog, user data, community, social,
    notifications, support), AuthManager, block check, installs heartbeat
  - `data/offline/` — Media3 episode downloads
  - `data/update/` — segmented, resumable in-app update downloader
