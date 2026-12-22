<div align="center">

# Frost Music Player

**Your offline music, with synced lyrics, Android Auto and an install under 3 MB.**

No accounts, no ads, no tracking. Plays what is already on your phone.

<p>
  <a href="https://github.com/JoeBuildsThings/frost-music-player/releases/latest"><img src="https://img.shields.io/github/v/release/JoeBuildsThings/frost-music-player?style=flat-square&label=Download&color=56d364&logo=android&logoColor=0b0f14" alt="Download the latest release" /></a>
  <a href="https://github.com/JoeBuildsThings/frost-music-player/actions/workflows/build.yml"><img src="https://github.com/JoeBuildsThings/frost-music-player/actions/workflows/build.yml/badge.svg" alt="Build status" /></a>
  <img src="https://img.shields.io/badge/Android-6.0%2B-0b0f14?style=flat-square&logo=android&logoColor=3DDC84" alt="Android 6.0 and newer" />
  <img src="https://img.shields.io/badge/Media3-1.10.1-0b0f14?style=flat-square" alt="AndroidX Media3 1.10.1" />
</p>

**[Download the APK](https://github.com/JoeBuildsThings/frost-music-player/releases/latest)**

</div>

## Why Frost

* **Opens straight to your music.** Your library loads from a saved copy instead of rescanning the phone on every launch.
* **Lyrics that follow the song.** Lyrics scroll with the song, the line being sung stays sharp and the rest softly blurs. Tap any line to jump to it.
* **Keeps your library safe.** One backup file carries favorites, playlists, play counts and settings to a new phone, even after a factory reset.

## Listening

* **Synced lyrics** from your own files first: an `.lrc` beside the song or the lyrics inside its tags. Songs without any are looked up on [LRCLIB](https://lrclib.net) and saved on your phone, so they work offline.
* **Home picks up where you left off.** The last song waits with one play button and what comes next beside it, then what you played, love and added lately.
* **A queue you can arrange.** Drag songs into order, swipe them out, undo, or save the lot as a playlist. Shuffle shows what really plays next.
* **Even volume** with ReplayGain levelling, a gentle fade between songs and an option to skip long silences.
* **Equalizer, bass boost, speed control and a sleep timer** that keeps running after you close the app.

## Everywhere you play

* **Android Auto.** Browse songs, albums, artists and playlists on the car screen, or just say "play Burna Boy on Frost".
* **Home screen widgets** in two sizes, plus lock screen, Bluetooth and headset controls.
* **Picks up where you stopped,** even after the app is closed.

## Your library, your way

* **Songs, albums, artists, genres, folders and playlists,** with search, sorting and hidden folders.
* **Pick several songs at once** to play, queue, favorite or add to a playlist.
* **Fix wrong song titles** inside Frost. Your audio files are never changed.
* **M3U playlists** save and load, so they move between Frost and other players.

## Install

1. Download the latest `Frost-Music-Player-*.apk` from **[Releases](https://github.com/JoeBuildsThings/frost-music-player/releases/latest)**.
2. Allow installs from your browser or file manager when Android asks.
3. Open Frost and allow access to your music.

Updates are offered inside the app. Every release is signed with the same key, so each one installs over the last.

## Privacy

Frost makes only two kinds of network request:

* **Update check:** at most every 6 hours, to GitHub Releases. It sends nothing about you.
* **Lyrics:** when you open the lyrics view for a song with no lyrics of its own, the title, artist, album and length of that one song go to LRCLIB. Turn **Online lyrics** off in Settings to stop this.

Everything else stays on your phone. Read the full **[privacy policy](PRIVACY.md)**.

## For developers

Kotlin, Jetpack Compose and AndroidX Media3 (ExoPlayer). Minimum Android 6.0 (API 23), target Android 15 (API 35).

Three layers, each with one job:

* **Compose UI** draws the screens and sends actions to `FrostViewModel`.
* **FrostViewModel** holds app state, scans the library and talks to the player through a `MediaController`.
* **PlaybackService** (`MediaLibraryService`) owns ExoPlayer, effects, the sleep timer, volume levelling and the Android Auto browse tree, so music keeps playing when the app is closed.

Where things live, under `app/src/main/java/com/joebuildsthings/frost/`:

* `playback/` playback, Android Auto, levelling and fades
* `lyrics/` lyrics parsing and the LRCLIB client
* `data/` library scan, caches, backups and M3U
* `ui/` screens, motion and the frost theme
* `widget/` home screen widgets
* `update/` in app updates

### Build

Needs JDK 17 and the Android SDK (`compileSdk 36`).

```bash
git clone https://github.com/JoeBuildsThings/frost-music-player.git
cd frost-music-player
./gradlew assembleDebug                        # debug APK
./gradlew lintDebug testDebugUnitTest          # the checks CI runs
./gradlew assembleRelease                      # minified release APK
```

Release signing reads `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` from the environment or a git ignored `keystore.properties`. CI publishes signed builds only from `v*` tags and refuses to publish without the key.

## Licence

Copyright 2026 Adebiyi Joseph Ayomide.

Frost is free software under the **[GNU General Public License v3.0](LICENSE)**. You may use, study, change and share it. If you publish a changed version, it must stay open source under the same licence.

Built by **[JoeBuildsThings](https://github.com/JoeBuildsThings)**.


