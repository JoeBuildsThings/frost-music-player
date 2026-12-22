# Frost Music Player Privacy Policy

Frost plays music stored on your phone. It has no accounts, no ads, no analytics and no servers of its own.

## Data Frost handles

| Data | Where it stays | Why |
| :--- | :--- | :--- |
| Your music files and their tags (title, artist, album, length, folder) | On your phone | To build the library you browse and play |
| Favorites, playlists, play counts, recently played, song info edits | On your phone, in Frost's private storage | To remember your library choices |
| Last queue and playback position | On your phone | To resume where you stopped |
| Settings (theme, equalizer, playback options) | On your phone | To keep your preferences |
| Saved lyrics | On your phone | So a song's lyrics load instantly and work offline after the first lookup |
| Backup and playlist files you export | Wherever you choose to save them | So you can move your data to another phone or player |

## Third parties

* **LRCLIB (lrclib.net).** When you open the lyrics view, Frost first looks for lyrics in the song file and in an .lrc file beside it, on your phone only. If there are none, it sends the title, artist, album and length of that one song to LRCLIB to find its lyrics. Your IP address is visible to LRCLIB, as with any web request. Nothing else is sent. Turn off **Settings > Lyrics > Online lyrics** to stop these requests; lyrics already saved keep working.
* **GitHub (api.github.com).** At most every 6 hours Frost asks GitHub Releases whether a newer version exists. The request carries no information about you or your library. Your IP address is visible to GitHub.
* **Android Auto, Bluetooth devices, the lock screen and other media controllers you use** can see the song playing, and Android Auto can browse your library, so it can show it on a car screen. Other apps cannot browse your library.

Frost does not sell, share or upload your library, your listening history or your playlists.

## Storage and retention

Everything lives in Frost's private app storage on your phone until you delete it. Uninstalling Frost or clearing its storage removes all of it. **Settings > Lyrics > Clear saved lyrics** removes saved lyrics. Android's own device backup may include Frost's settings and lists if you have it turned on.

## Your rights

All your data is on your phone, so you control it directly: **Settings > Backup > Back up** exports it as a readable JSON file, edits are made in the app, and clearing storage or uninstalling deletes it. There is no copy elsewhere to request.

## Children

Frost has no age requirement and collects no personal information from anyone.

## Security

Frost's data sits in private app storage that other apps cannot read. Network requests use HTTPS only. Frost only plays files from Android's media library, never files or links other apps try to hand it.

## Contact

Questions or requests: open an issue at https://github.com/JoeBuildsThings/frost-music-player/issues

## Changes

This policy is updated whenever Frost's data handling changes. Last updated: December 2026.
