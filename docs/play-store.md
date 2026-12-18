# Publishing on Google Play

This is the maintainer's checklist for the Play Console. The store listing texts and graphics are in [`fastlane/metadata/android`](../fastlane/metadata/android), with `en-US` as the default language and `fi-FI` as a translation.

## Status (16 December 2026, not tested on a device)

| Item | State |
|---|---|
| Version | `1.10.0`, versionCode 13. Tag `v1.10.0` = `0cc5617`, released on GitHub with the APK. Play has seen no version codes yet, so 13 can be the first upload. |
| targetSdk / compileSdk | 36. Required for new apps from 31 August 2026. minSdk 24. |
| Permissions (merged release manifest) | `NFC`, `VIBRATE`, `ACCESS_NETWORK_STATE` (from ML Kit's datatransport). `INTERNET` is stripped. No camera or media permissions: the camera goes through `TakePicture` and pictures come from the photo picker. |
| 16 KB pages | The only native library, `libandroidx.graphics.path.so`, has 16 KB-aligned LOAD segments. |
| Signing | The GitHub 1.9.0 (drag reorder) and 1.10.0 APKs share one certificate, SHA-256 `53:37:7E:BF:96:E9:61:40:…:36:17:3D`, so 1.9.0 updates to 1.10.0 in place. |
| AAB | `app/build/outputs/bundle/release/app-release.aab`, built on 16 December from `0cc5617` and signed with the release key. Ready to upload. |
| Repository | **Private.** Every link to `github.com/Jaakkonen/etuilija` 404s for the public: the privacy policy URL, the About dialog's repo link, and PRIVACY.md's issues and history links. |
| Developer account | Personal, created December 2026, so the 12-tester rule applies. On 16 December Play Console still required four verifications before it allows *Create app*: identity document, trader status, access to an Android device, and phone number. |

## 1. Developer account and creating the app

- Sign in at <https://play.google.com/console>. Without an account, sign up at <https://play.google.com/console/signup>: a personal account costs 25 USD once and needs identity, phone and Android device verification. Only Jaakko can do this.
- A **personal** account created after 13 November 2023 must run a **closed test with at least 12 testers, opted in for 14 days**, before it can apply for production. What counts is the developer account's creation date, not the Google account's. Organization accounts and older accounts are exempt. Internal testing has no such requirement.
- Create the app: name *Etuilija*, package `fi.jaakkonen.etuilija`, default language English (United States), App, Free, automatic protection (installer check) off.

## 2. App signing: reuse the GitHub release key

Play installs and the GitHub APKs share one signature, so users can update across the two. The key is `signing/release.jks` (alias `etuilija`).

1. Open Test and release → App integrity → App signing → Change app signing key → *Export and upload a key from Java keystore*.
2. Download `pepk.jar` and the encryption public key. You need a JDK; this laptop has no `java` on PATH, so use for example `nix shell nixpkgs#jdk17`. Then run:

   ```sh
   java -jar pepk.jar --keystore=signing/release.jks --alias=etuilija \
     --output=signing/play-key.zip --include-cert --rsa-aes-encryption \
     --encryption-key-path=encryption_public_key.pem
   ```

3. Upload `signing/play-key.zip`. If no separate upload key is registered, the same key signs the uploads.

Do this **before** the first bundle upload, even for internal testing. Otherwise Play generates its own key, and a GitHub install can't update to a Play build without being uninstalled first, which deletes the user's cards.

## 3. Build and upload

```sh
git worktree add ../etuilija-play v1.10.0 && cd ../etuilija-play
./gradlew bundleRelease   # app/build/outputs/bundle/release/app-release.aab
```

The worktree needs `signing/` (git-ignored), or the `ETUILIJA_*` environment variables. Without them the bundle is signed with the debug key, and Play rejects it once the app signing key is set.

Every upload needs a versionCode Play hasn't seen. Codes used only on GitHub don't count. Keep Play and GitHub on the same code sequence, so a Play build always updates a GitHub install. Upload `app/build/outputs/mapping/release/mapping.txt` with each bundle, so crash reports are deobfuscated. The release notes are in `fastlane/metadata/android/<language>/changelogs/<versionCode>.txt`.

## 4. Testing tracks

1. **Internal testing** (Test and release → Testing → Internal testing): up to 100 testers from an email list, no review, and you can start before the rest of the setup is done. The first upload may show a placeholder name and listing for up to 48 hours. Testers join through the opt-in link on the track page.
2. **Closed testing**: reviewed. It needs everything in sections 5 to 7, including a privacy policy URL that works publicly. This is also the 12-tester, 14-day track when that rule applies.
3. **Production**: needs a closed test first (on personal accounts that fall under the rule), then *Apply for production*.

## 5. App content

| Section | Answer |
|---|---|
| Privacy policy | A public URL. See [Privacy policy hosting](#privacy-policy-hosting). |
| Ads | No ads |
| App access | All functionality is available without special access |
| Content rating | IARC questionnaire, category *Utility / Productivity*: no to every content question, giving *Everyone / PEGI 3* |
| Target audience | 18 and over. The app is not designed for children. |
| News app | No |
| Government app | No |
| Financial features | My app doesn't provide any financial features. Loyalty cards are not payments. |
| Health | No |
| Data safety | See below |

### Data safety

**What the app itself does.** Etuilija has no `INTERNET` permission, no accounts and no analytics. Card numbers are stored in `SharedPreferences` on the phone. They leave it only over NFC to a checkout reader, or as a QR code on screen, both at the user's request. Images are decoded on the phone (ZXing for codes, ML Kit for text), and the camera photo stays in the app's cache. By Play's definition, data that is only processed on the device is not collected.

**ML Kit is the open question.** `play-services-mlkit-text-recognition` is a *thin* ML Kit feature: the model comes from Google Play services. Google's [ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure) says the ML Kit Android SDKs collect device information, app information, performance metrics and, for thin features, a *device identifier*, all for "diagnostics and usage analytics". The data is encrypted in transit and not shared with third parties. The page also says that the **app developer is responsible** for declaring it in Data safety. ML Kit's [terms](https://developers.google.com/ml-kit/terms) say images and recognized text are not sent.

Stripping `INTERNET` blocks ML Kit's in-app upload path (datatransport, Google's CCT logging endpoint). Thin features can also log through Google Play services, which has its own network access. We have not measured whether anything is actually sent: [this exact question](https://github.com/googlesamples/mlkit/issues/1076) has no answer from Google. "No data collected" is therefore not something we can show to be true. This was checked against search summaries of the official pages, not a full read of them.

Choose one:

- **A. Declare ML Kit's diagnostics (recommended while ML Kit stays).** Data collected: *App info and performance → Diagnostics*, and *Device or other IDs*. For both: not shared, not processed ephemerally, and the purpose is **Analytics**. Play's purposes are a fixed list, and Play defines Analytics as "monitor app health, diagnose and fix bugs or crashes, make performance improvements". Diagnostics fall under that, even though the app has no analytics of its own. Data is encrypted in transit: Yes. Users can request deletion: No. ML Kit starts only when the user scans an image, so check the form's own definitions when choosing between *required* and *optional*. Over-declaring isn't a policy violation; under-declaring is.
- **B. "No data collected"** holds only if ML Kit is removed: drop the OCR fallback and keep ZXing for barcodes and QR codes. That is an app change and a new version, so it's Jaakko's call. With ML Kit gone, `ACCESS_NETWORK_STATE` and the datatransport components go too.

**Android backup.** `allowBackup="true"` with no backup rules, so Android's Auto Backup can copy the cards into the user's own Google account backup. The app never receives this data. I found no Play rule covering OS backup either way. PRIVACY.md already discloses it. To keep cards out of backups, add backup rules, at the cost of losing them on a phone switch.

### Privacy policy hosting

Play needs an active, public, non-geofenced web page that isn't a PDF and that only you can edit. The repository doesn't have to be public. Ways to do it, simplest first:

1. **Public GitHub gist** with the PRIVACY.md text, for example `https://gist.github.com/Jaakkonen/<id>`. Free, nothing else becomes public, and the revision history is visible.
2. **A small public repository with GitHub Pages**, for example `etuilija-site` → `https://jaakkonen.github.io/etuilija-site/privacy/`. There's room for a support page too.
3. **GitHub Pages from the private repository.** On a paid personal plan (GitHub Pro), Pages can publish from a private repository and the site is public. On the free plan it can't.
4. **An own domain**, for example a static page served from the Gollum cluster.

Before hosting it apart from the repository, change three things in PRIVACY.md:

- **Contact:** give the developer email from the store listing instead of GitHub issues.
- **Changes:** drop the commit-history link, or point it at the gist or site history.
- Update the "Last updated" date.

When the URL is settled, consider a "Privacy policy" link in the About dialog. Play asks for the policy inside the app as well for apps that handle personal data. The About dialog's repo link, `REPO_URL` in `AboutDialog.kt`, also 404s while the repository is private.

## 6. Store listing

Copy the texts from `fastlane/metadata/android/<language>/`: `title.txt` (at most 30 characters), `short_description.txt` (at most 80) and `full_description.txt`. Upload the `images/` folder: `icon.png` (512×512), `featureGraphic.png` (1024×500) and `phoneScreenshots/`.

- Category: Shopping. Contact email: required, and shown publicly.
- The description offers NFC reading for S-Etukortti only: plastic Plussa cards have no chip (see `PlussaCardReader`). It also leaves out the source code link while the repository is private.
- The listing names S-Etukortti, K-Plussa and Lidl Plus only to describe compatibility, and ends with a non-affiliation statement. Keep store names and logos out of the title, the icon and the screenshots' framing. Brand names in the short description are the most likely reason for a metadata or impersonation rejection. If review objects, move them out of the short description.
- The screenshots are English, cropped to 540×1080 from an emulator without NFC, so the wallet shows "NFC emulation not available". `fi-FI/images/phoneScreenshots/` is empty, so Play shows the English ones. Replace them with real-phone screenshots in both languages before the closed test. Use dummy card numbers, and crop 20:9 screenshots to at most 2:1.

## 7. Android developer verification

Google is rolling out developer verification for apps installed outside Play as well. Register the package `fi.jaakkonen.etuilija` and the release certificate in the Android Developer Console, so the GitHub APKs keep installing on certified devices.

## 8. QA before promoting a build

This needs a real NFC phone with Google Play services, and ideally a second NFC phone or a real checkout terminal. Use **dummy card numbers** throughout. The emulator can't do HCE.

- [ ] **Upgrade, no data loss:** install GitHub 1.9.0, add three dummy cards and reorder them, then install the Play internal test build from the Play Store. It updates in place, and the cards and their order are unchanged.
- [ ] **Signature:** in Play Console → App integrity, the app signing certificate SHA-256 is `53:37:7E:BF:…:36:17:3D`, the same as the GitHub APKs.
- [ ] **Fresh install:** the empty state shows, and NFC on, NFC off and no-HCE devices each show the right status card.
- [ ] **Terminal reads, app closed and screen on:** S-Etukortti and K-Plussa each read once, with the toast and buzz. Google Wallet still pays afterwards.
- [ ] **Lidl Plus:** the QR code shows from the card and from the Quick Settings tile.
- [ ] **Adding cards:** NFC read from a real card or Plussa-mobiilikortti, camera scan, screenshot with a barcode, and screenshot with the number only as text (the ML Kit path; the first use may download the model).
- [ ] **Language:** Finnish and English through the per-app language setting.
- [ ] **Delete a card,** restart, and it stays gone.
- [ ] **Pre-launch report** in Play Console shows no crashes on Android 16.

## 9. Release handoff

| Step | Who |
|---|---|
| Finish the developer account verifications in Play Console | Jaakko |
| Create the app (section 1) | Jaakko |
| Upload the existing signing key with PEPK (section 2) | Jaakko, locally, with the keystore |
| Build the AAB from `v1.10.0` (section 3) | Done 16 December |
| Internal test: email list, upload the AAB and mapping, roll out, install on own phone | Jaakko |
| Section 8 QA on a real phone | Jaakko |
| Decide on Data safety A or B; pick privacy policy hosting and publish it | Jaakko |
| Review the listing texts, take real screenshots (section 6), fill in App content | Jaakko, with drafts from an agent |
| Closed test with 12 or more testers for 14 days, if the rule applies; then apply for production | Jaakko |
| Developer verification for GitHub APKs (section 7) | Jaakko |
