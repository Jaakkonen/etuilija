# Publishing on Google Play

This is the maintainer's checklist for the Play Console. The store listing texts and graphics are in [`fastlane/metadata/android`](../fastlane/metadata/android), with `en-US` as the default language and `fi-FI` as a translation.

## 1. Create the app

- App name: *Etuilija – Loyalty Cards*. Default language: English (United States).
- App or game: App. Free.
- A personal developer account created after 13 November 2023 must run a **closed test with at least 12 testers for 14 days** before it can apply for production access. What counts is the date the Play developer account was created, not the Google account's age. An older developer account can publish straight away.

## 2. App signing: reuse the GitHub release key

Play installs and the GitHub APKs share one signature, so users can update across the two. The key is `signing/release.jks` (alias `etuilija`, RSA 4096, valid until 2054, SHA-256 `53:37:7E:BF:96:E9:61:40:…`).

1. Open Test and release → App integrity → App signing → Change app signing key → *Export and upload a key from Java keystore*.
2. Download `pepk.jar` and the encryption public key, then run:

   ```sh
   java -jar pepk.jar --keystore=signing/release.jks --alias=etuilija \
     --output=signing/play-key.zip --include-cert --rsa-aes-encryption \
     --encryption-key-path=encryption_public_key.pem
   ```

3. Upload `signing/play-key.zip`. If no separate upload key is registered, the same key signs the uploads. You can register a separate upload key later under App integrity.

Do this **before** the first bundle upload. After that, Play has already generated its own key.

## 3. Build and upload

```sh
./gradlew bundleRelease   # app/build/outputs/bundle/release/app-release.aab
```

Bump `versionCode` in `app/build.gradle.kts` for every upload. Play rejects a code it has already seen, including codes already used by GitHub releases. Upload `app/build/outputs/mapping/release/mapping.txt` with each bundle, so crash reports are deobfuscated.

## 4. App content

| Section | Answer |
|---|---|
| Privacy policy | `https://github.com/Jaakkonen/etuilija/blob/main/PRIVACY.md` (works once the repository is public) |
| Ads | No ads |
| App access | All functionality is available without special access |
| Content rating | IARC questionnaire, category *Utility / Productivity*: no to every content question, giving *Everyone / PEGI 3* |
| Target audience | 18 and over. The app is not designed for children. |
| News app | No |
| Government app | No |
| Financial features | None. Loyalty cards are not payments. |
| Health | No |
| Data safety | See below |

### Data safety

Answer **No data collected**. Etuilija has no `INTERNET` permission, and card numbers leave the phone only over NFC or as a QR code on screen. The text recognition model runs inside Google Play services. Its [diagnostics](https://developers.google.com/ml-kit/android-data-disclosure) come from the platform, not from the app, and Google leaves it to the developer to decide how to declare them. PRIVACY.md still mentions them for transparency.

## 5. Store listing

Copy the texts from `fastlane/metadata/android/<language>/`: `title.txt` (at most 30 characters), `short_description.txt` (at most 80) and `full_description.txt`. Upload the `images/` folder: `icon.png` (512×512), `featureGraphic.png` (1024×500) and `phoneScreenshots/`.

- Category: Shopping. Contact email: required, and shown publicly.
- The listing names S-Etukortti, K-Plussa and Lidl Plus only to describe compatibility, and ends with a non-affiliation statement. Keep store names and logos out of the title, the icon and the screenshots' framing, so the listing doesn't read as an official app.
- The current screenshots are English, cropped to 540×1080 from an emulator without NFC, so the wallet shows "NFC emulation not available". Before the production launch, replace them with screenshots from a real phone, in both English and Finnish. Play accepts at most a 2:1 aspect ratio, so crop 20:9 phone screenshots.

## 6. Android developer verification

Google is rolling out developer verification for apps installed outside Play as well. Register the package `fi.jaakkonen.etuilija` and the release certificate in the Android Developer Console, so the GitHub APKs keep installing on certified devices.
