# Etuilija

Etuilija is unified app bringing Finnish grocery store loyalty cards under one snappy app.

- **K-Plussa** - Read your loyalty card without opening the app before paying
- **S-Etukortti** - Read your loyalty card without opening the app before paying
- **Lidl Plus** - QR code for the checkout scanner (no Lidl Pay support)

Unique feature of and motivation to build Etuilija is the support of using S-etukortti without opening the app. K-group has similar feature for Plussakortti via [Plussa-mobiilikortti](https://play.google.com/store/apps/details?id=com.plussa.mobileplussacard) app, while S-group requires one to open their [S-mobiili](https://play.google.com/store/apps/details?id=fi.spankki) app to the foreground in order to use their loyalty card. Normal Lidl Plus app in turn takes multiple seconds to load and start just to show static QR code.

Etuilija supports importing your existing loyalty cards via tapping them on your phone, or by reading a QR code or a barcode with your camera or photos app.

Touch and hold a card, then drag it to reorder the wallet. Move up and Move down are also available in each card’s menu.

<p align="center">
  <img src="docs/screenshots/wallet.png" width="30%" alt="Wallet">&nbsp;
  <img src="docs/screenshots/edit.png" width="30%" alt="Editing a card">&nbsp;
  <img src="docs/screenshots/qr.png" width="30%" alt="Lidl Plus QR code">
</p>

## Build

```sh
./gradlew test             # unit and property tests
./gradlew assembleRelease  # app/build/outputs/apk/release/
```

Pre-built APKs can be found from Github [Releases](https://github.com/Jaakkonen/etuilija/releases).
