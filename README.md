# Etuilija

![Etuilija: S-Etukortti, K-Plussa & Lidl Plus in one quick wallet](fastlane/metadata/android/en-US/images/featureGraphic.png)

Etuilija is an open source Android app that brings Finnish grocery store loyalty cards together in one fast app.

- **K-Plussa** - Read your loyalty card without opening the app before paying
- **S-Etukortti** - Read your loyalty card without opening the app before paying
- **Lidl Plus** - QR code for the checkout scanner (no Lidl Pay support)

Unique feature of and motivation to build Etuilija is the support of using S-etukortti without opening the app. K-group has similar feature for Plussakortti via [Plussa-mobiilikortti](https://play.google.com/store/apps/details?id=com.plussa.mobileplussacard) app, while S-group requires one to open their [S-mobiili](https://play.google.com/store/apps/details?id=fi.spankki) app to the foreground in order to use their loyalty card. Normal Lidl Plus app in turn takes multiple seconds to load and start just to show static QR code.

Etuilija supports importing your existing loyalty cards via tapping them on your phone, or by reading a QR code or a barcode with your camera or photos app.

Touch and hold a card, then drag it to reorder the wallet. Move up and Move down are also available in each card’s menu.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="30%" alt="Wallet">&nbsp;
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="30%" alt="Editing a card">&nbsp;
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="30%" alt="Lidl Plus QR code">
</p>

## Privacy

Etuilija has no internet permission, no accounts, no ads and no analytics. Card numbers stay on the phone. See the [privacy policy](PRIVACY.md).

## Build

Requires JDK 17 and the Android SDK (platform 36).

```sh
./gradlew test             # unit and property tests
./gradlew assembleRelease  # APK: app/build/outputs/apk/release/
./gradlew bundleRelease    # Play Store bundle: app/build/outputs/bundle/release/
```

Release builds are signed with the key in `signing/keystore.properties`, or with the key named by the `ETUILIJA_KEYSTORE*` environment variables (see `app/build.gradle.kts`). When neither is set, they fall back to the debug key.

Pre-built APKs are on GitHub [Releases](https://github.com/Jaakkonen/etuilija/releases). Play Store listing texts and graphics are in [`fastlane/metadata/android`](fastlane/metadata/android).

## Contributing

Issues and pull requests are welcome. Please run `./gradlew test` before sending a change. If you add or change user-visible text, update both `values/strings.xml` and `values-fi/strings.xml`.

## License

Copyright 2026 Jaakko Sirén. Licensed under the [Apache License 2.0](LICENSE).

Etuilija is an independent project. It is not affiliated with, endorsed by or sponsored by SOK / S-Group, Kesko or Lidl. S-Etukortti, K-Plussa and Lidl Plus are trademarks of their respective owners.
