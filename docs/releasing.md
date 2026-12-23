# Releasing Purrlight

## Publish a version

```
git checkout main && git pull
git tag v1.4.0
git push origin v1.4.0
```

GitHub Actions tests that commit, builds a signed release APK, checks the signature, installs it on an emulator, then publishes it on the [Releases page](../../../releases). It takes about 10 minutes.

| | Format | Example |
|---|---|---|
| Version tag | `vMAJOR.MINOR.PATCH` | `v1.4.0` |
| Test version tag | the same plus `-` and a label, published as a pre-release | `v1.4.0-beta.1` |
| APK file | always the same name | `purrlight.apk` |

- The app's version name is the tag without the `v`. Its version code is the Build workflow's run number, so it goes up every time.
- Start at `v1.1.0`. Builds before this were named 1.0.1, 1.0.2 and so on.
- For your own release notes, add `.github/release-notes/v1.4.0.md` before tagging.
- Never move or reuse a version tag. Publish a new one instead.
- The rolling `latest` tag still holds the newest test build from `main`, because purrspective.uk downloads from it. Once the site uses the version tags, delete the `release` job in `build.yml` and the `latest` release.

## Signing secrets (one time)

The key is the one Purrlight has always used, so updates keep people's highlights and Google Drive backups keep working. It lives in two GitHub Actions secrets, `SIGNING_KEYSTORE_BASE64` and `SIGNING_KEYSTORE_PASSWORD`.

With the [GitHub CLI](https://cli.github.com) signed in, paste this in a terminal. It copies both from the last commit that had them and prints neither.

```
repo=thangkieu/purrlight-android; old=8219cad
gh api "repos/$repo/contents/keystore/purrlight.keystore?ref=$old" --jq .content | tr -d '\n' \
  | gh secret set SIGNING_KEYSTORE_BASE64 -R "$repo"
gh api "repos/$repo/contents/app/build.gradle.kts?ref=$old" -H "Accept: application/vnd.github.raw" \
  | sed -n 's/.*storePassword = "\(.*\)".*/\1/p' | tr -d '\n' \
  | gh secret set SIGNING_KEYSTORE_PASSWORD -R "$repo"
```

## About the key

- **Don't lose it.** GitHub can't show a secret again. Without the key, nobody can update without uninstalling first, which deletes their highlights. Keep a copy in your password manager.
- **It's still in the old commits.** Don't make this repo public or share access to it without changing the key first.
- **Changing it affects Google Drive.** Drive backups check the key's SHA-1, so a new key needs its own Android client in Google Cloud.
