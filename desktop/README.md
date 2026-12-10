# KaiRox for Windows (Desktop)

The Windows desktop version of **KaiRox**, Md's anime streaming app. It sits
alongside the Android app — same Firebase catalog (project `kairox-782bb`),
same accounts, same sky-blue (#38BDF8) identity — as a native Windows
program with a proper installer, `KaiRox-Setup.exe`.

Built with **Kotlin + Compose Multiplatform Desktop (JVM)**. The Android app
stays exactly as it is; this is a separate project (see `PLAN.md`).

## What works (Phase 1)

- **Home** — rails from the live catalog (Featured, Trending, Popular,
  Recently added, biggest genres)
- **Library** — the whole published catalog in a grid
- **Search** — same forgiving matching as the Android app (partial words,
  reordered words, squashed words, punctuation ignored)
- **Details** — banner, poster, synopsis, genres, season picker, episode
  list with dub/sub and audio-language badges
- **Player** — VLC engine: play/pause, seek bar, time labels, volume,
  fullscreen, plain-words error states
- **Accounts** — email/password sign-in and sign-up (same accounts as the
  Android app), session kept on the PC; guests can browse and watch
  everything without signing in
- Loading / error / empty states everywhere; no dead buttons

## Requirement: VLC must be installed

Playback uses the **VLC engine** (via [vlcj](https://github.com/caprica/vlcj))
because the catalog's files are mostly MKV/HEVC, which lighter players
can't handle. vlcj drives the VLC native libraries, so **VLC media player
(64-bit) must be installed on the PC** — free from
[videolan.org](https://www.videolan.org/vlc/). If VLC is missing, KaiRox
still opens and browses normally, and the player screen explains in plain
words that VLC needs to be installed.

## How it is built

jpackage only builds installers for the OS it runs on, so the `.exe` is
produced by GitHub Actions on a `windows-latest` runner
(`.github/workflows/build-windows.yml`): JDK 17 + Gradle 8.9 →
`gradle packageDistributionForCurrentOS` → the EXE is staged as
`KaiRox-Setup.exe` and uploaded as the workflow artifact
**`KaiRox-windows-installer`** (an MSI with the same content is included).

On a Windows PC with JDK 17 and Gradle 8.9 installed, the same build works
locally:

```
gradle run                              # run the app without installing
gradle packageDistributionForCurrentOS  # build EXE + MSI under build/compose/binaries/main/
```

(If you want the Gradle wrapper scripts, run `gradle wrapper --gradle-version 8.9`
once on a machine with Gradle installed and commit the generated files.)

## How it talks to Firebase

There is no Firebase SDK for desktop JVM, so the app uses REST:

- **Firestore REST** (`firestore.googleapis.com/v1/...:runQuery`) for the
  catalog — the exact same published-only queries as the Android app, which
  the live Firestore rules allow guests to read.
- **Firebase Auth REST** (`identitytoolkit.googleapis.com`) for
  email/password sign-in/sign-up. Only the refresh token is stored, in
  `~/.kairox/session.properties`; the password is never saved.

The API key in `Config.kt` is the public client key from the Android app's
`google-services.json` — access control lives in the Firestore rules, not
in the key.

## Phase-1 scope and known limits

- **VLC must be installed separately** (above). Bundling the VLC natives
  into the installer is a possible later step.
- **No Google sign-in yet** — planned for Phase 2 (browser loopback OAuth).
  Email/password works with the same accounts.
- **No community, chat, watch rooms, My List sync or downloads yet** —
  Phase 2, same as the plan. Watching works fully in Phase 1.
- **Fullscreen is window-level** (the app window goes fullscreen and the
  top bar hides). Exit with the fullscreen button in the player controls.
- **Seeking** in streamed files depends on the file host answering range
  requests (archive.org does); a few files may only support limited seeks.
- Posters load over plain HTTP with an in-memory cache only — they are
  re-fetched on the next launch.
- The Windows build is verified by CI on a real Windows runner; it cannot
  be compiled on Linux because the installer and the VLC surface are
  Windows pieces.
