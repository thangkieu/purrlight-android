# Purrlight

A small offline Android app for your book highlights: a few each day to read and rate (Again, Good or Easy), the same spaced repetition as the Telegram highlights bot, with a cat who reacts as you go. Everything stays on the phone. Backups go to your own Google Drive or a phone folder, only when you turn them on.

## Install

Open the [newest release](../../releases/latest) on your phone, download `purrlight.apk` and open it. Android asks once to allow installs from your browser. New versions install over the old one and keep your highlights. Coming from a version before 1.1.0 takes [one reinstall](../../releases/tag/v1.1.0).

## What it does

- **Review:** a daily set (1 to 20, due ones first, then new ones) at the hour you pick. Rate each with Again, Good or Easy. Favourites come back at least once a month.
- **Reminder:** a daily notification set on the phone itself, so it comes with no internet and after a restart. Android may show it a little late until you allow exact alarms in Settings. Tapping it opens the highlight to rate.
- **Widgets:** a wide one with the next highlight, and a small one with how many are left.
- **Library:** search that ignores accents, favourites, what's due, books, editing and adding. Share text from any app to "Save to Purrlight"; a first line like `Title | Author` files it under that book and a last line `Note: ...` becomes your note, as with the bot.
- **Import:** markdown notes (the bot's and Readwise's format), Kindle's `My Clippings.txt`, and the bot's `_state/reviews.json`, which carries each highlight's schedule over. A note with the same file name replaces that book. The bot itself isn't touched.
- **Backup:** Google Drive (only the files Purrlight makes, in a "Purrlight backups" folder, last five kept from each phone, labelled with its name), weekly when you open the app, plus an optional weekly copy to a phone folder. An empty library is never backed up by itself. An optional passphrase locks backups (AES-GCM). Restoring shows the date and counts first, and keeps what you had before each of the last five restores so you can go back. It's backup and restore only: two phones don't sync.
- **Export:** every book back to markdown in the bot's format, in one zip.

## Google Drive setup (one time)

Drive backups need Purrlight's Android client in Google Cloud. Purrlight has its own project, separate from Purrdo's:

1. Open [Google Cloud console > Credentials](https://console.cloud.google.com/apis/credentials) in that project.
2. **Create credentials > OAuth client ID**, type **Android**.
3. Package name: `com.thangkieu.purrlight`
4. SHA-1 of the signing key: `D1:76:66:00:A2:B0:4D:A8:B4:36:FC:9D:A2:80:54:83:FA:1D:37:1D`
5. Create. There's nothing to copy into the app.

The project also needs the Google Drive API turned on and the `drive.file` scope on its consent screen. If the consent screen is in Testing, your Google account must be on its test users list. Until this is done, Connect Google Drive says "Google Drive isn't set up for Purrlight yet (Google's code 10)". Phone folder backups work without it.

## Website

The homepage, privacy policy and terms of use are in [`website/`](website/README.md), for `purrlight.purrspective.uk`. If the app starts storing or sending something new, update the privacy policy first.

## Build

GitHub Actions builds every push to `main`: unit tests, the APK, device tests and a 600-tap check on an Android emulator. A version tag like `v1.4.0` publishes a signed release: see [releasing](docs/releasing.md).

Locally: `./gradlew testDebugUnitTest assembleDebug` with JDK 17 and the Android SDK.

Published builds are signed with a key kept in GitHub secrets, not in the repo. Local builds use your computer's debug key, so they don't install over a published Purrlight.
