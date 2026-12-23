# Purrlight

A small offline Android app for your book highlights: a few each day to read and rate (Again, Good or Easy), the same spaced repetition as the Telegram highlights bot, with a cat who reacts as you go. Everything stays on the phone. Backups go to your own Google Drive or a phone folder, only when you turn them on.

## Install

Open the [latest release](../../releases/tag/latest) on your phone, download `purrlight.apk` and open it. Android asks once to allow installs from your browser. New builds install over the old one and keep your highlights.

## What it does

- **Review:** a daily set (1 to 20, due ones first, then new ones) at the hour you pick. Rate each with Again, Good or Easy. Favourites come back at least once a month.
- **Reminder:** a daily notification set on the phone itself, so it comes on time with no internet and after a restart. Tapping it opens the highlight to rate.
- **Widgets:** a wide one with the next highlight, and a small one with how many are left.
- **Library:** search that ignores accents, favourites, what's due, books, editing and adding. Share text from any app to "Save to Purrlight"; a first line like `Title | Author` files it under that book and a last line `Note: ...` becomes your note, as with the bot.
- **Import:** markdown notes (the bot's and Readwise's format), Kindle's `My Clippings.txt`, and the bot's `_state/reviews.json`, which carries each highlight's schedule over. A note with the same file name replaces that book. The bot itself isn't touched.
- **Backup:** Google Drive (only the files Purrlight makes, in a "Purrlight backups" folder, last five kept), weekly when you open the app, plus an optional weekly copy to a phone folder. An optional passphrase locks backups (AES-GCM). Restoring keeps a safety copy so you can undo it.
- **Export:** every book back to markdown in the bot's format, in one zip.

## Google Drive setup (one time)

Drive backups need Purrlight's Android client in Google Cloud. Use the same project as Purrdo:

1. Open [Google Cloud console > Credentials](https://console.cloud.google.com/apis/credentials) in that project.
2. **Create credentials > OAuth client ID**, type **Android**.
3. Package name: `com.thangkieu.purrlight`
4. SHA-1 of the signing key: `52:24:C7:EC:EC:6E:6C:B0:92:28:FD:99:F9:03:BE:87:05:F4:89:DE`
5. Create. There's nothing to copy into the app.

The Drive API and the `drive.file` scope are already set up in that project for Purrdo. If the consent screen is in Testing, your Google account must be on its test users list. Until this is done, Connect Google Drive says "Google Drive isn't set up for Purrlight yet (Google's code 10)". Phone folder backups work without it.

## Website

The homepage, privacy policy and terms of use are in [`website/`](website/README.md), for `purrlight.purrspective.uk`. If the app starts storing or sending something new, update the privacy policy first.

## Build

GitHub Actions builds every push to `main`: unit tests, the APK, device tests and a 600-tap check on an Android emulator, then replaces the `latest` release with the new `purrlight.apk`. A version tag like `v1.4.0` publishes a signed release: see [releasing](docs/releasing.md).

Locally: `./gradlew testDebugUnitTest assembleDebug` with JDK 17 and the Android SDK.

Published builds are signed with a key kept in GitHub secrets, not in the repo. Local builds use your computer's debug key, so they don't install over a published Purrlight.
