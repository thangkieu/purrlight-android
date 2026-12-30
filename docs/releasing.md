# Releasing Purrlight

## Publish a version

```
git checkout main && git pull
git tag v1.4.0
git push origin v1.4.0
```

Or [create a release](https://github.com/thangkieu/purrlight-android/releases/new) on GitHub's website with a new tag on `main`. The APK is attached to it once the build finishes.

GitHub Actions tests that commit, builds a signed release APK, checks the signature, installs it on an emulator, then publishes it on the [Releases page](../../../releases). It takes about 10 minutes.

| | Format | Example |
|---|---|---|
| Version tag | `vMAJOR.MINOR.PATCH` | `v1.4.0` |
| Test version tag | the same plus `-` and a label, published as a pre-release | `v1.4.0-beta.1` |
| APK file | `purrlight-VERSION.apk` | `purrlight-1.4.0.apk` |
| Same APK for the website | always the same name | `purrlight.apk` |

- The app's version name is the tag without the `v`. Its version code is the Build workflow's run number, so it goes up every time.
- Keep `purrlight.apk` on every release. purrspective.uk's download button looks for that name.
- Start at `v1.1.0`. Builds before this were named 1.0.1, 1.0.2 and so on.
- For your own release notes, add `.github/release-notes/v1.4.0.md` before tagging.
- Never move or reuse a version tag. Publish a new one instead.
- To try a build from `main` without publishing it, download `purrlight-dev.NUMBER` from its run on the [Actions page](../../../actions).

## The signing key

The key lives in two GitHub Actions secrets, `SIGNING_KEYSTORE_BASE64` and `SIGNING_KEYSTORE_PASSWORD`. It was made on thangkieu's Mac in December 2026 and has never been in this repo. The build refuses to publish anything whose certificate doesn't match `SIGNING_CERT` in `build.yml`.

- **Don't lose it.** GitHub can't show a secret again. Without the key, nobody can update without uninstalling first, which deletes their highlights. Keep `purrlight.keystore` and its password in a password manager.
- **Don't change it.** Android only installs an update signed with the same key, and Google Drive backups check its SHA-1 (see the README).
- **The older key in this repo's history is retired.** It signed the builds before `v1.1.0`, so moving from one of those to `v1.1.0` or later takes one uninstall and reinstall.

To add the secrets again from the backup, open [New secret](https://github.com/thangkieu/purrlight-android/settings/secrets/actions/new). On a Mac, `base64 -i purrlight.keystore | tr -d '\n' | pbcopy` copies the first value without showing it.

## Google Play

Play takes the same build as a bundle. Download `purrlight-play-bundle` from the version tag's run on the [Actions page](../../../actions) and upload the `.aab` inside it in Play Console. It comes from the same run as the APK, so the version code matches and goes up every time.

**Use Purrlight's own key on Play.** Before the first open test or production release, open Play Console > App signing > **Change key**, choose to provide your own key, and follow Google's steps with `purrlight.keystore` on the Mac that holds it. If Google makes a new key instead, phones with the APK can't update from Play without uninstalling, which deletes their highlights, and Drive backup stops working in the Play version.

Purrlight asks for `SCHEDULE_EXACT_ALARM`, which each person can allow in Settings, and not `USE_EXACT_ALARM`. Google Play only accepts that one from alarm clock and calendar apps.
