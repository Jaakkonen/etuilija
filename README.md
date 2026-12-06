# Etuilija

Finnish loyalty cards on Android, without the chain apps.

- **K-Plussa** – emulated over NFC (HCE) in the background. Tap the phone at checkout with the screen on; Google Wallet stays the default for payment. The number can be typed, scanned from the barcode, or read over NFC from a contactless card that carries K-Plussa (or from a phone with the Plussa app open).
- **S-Etukortti** – over NFC while Etuilija is open: tap for the Bonus, then tap again to pay. S-Group terminals look for the card where payment cards are, so Android only lets an open app answer. For the most faithful result, read your plastic S-Etukortti with the phone once ("Read from my S-Etukortti"): Etuilija then replays exactly what the card answers.
- **Lidl Plus** – QR code for the checkout scanner, also from a Quick Settings tile.

Add a number by typing it, scanning the card's barcode, or picking a screenshot of the chain app. Screenshots that show the number only as text are read with on-device text recognition when Google Play services is available. The app has no internet permission.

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

Release builds are signed with the key in `signing/keystore.properties` (git-ignored) or the `ETUILIJA_KEYSTORE*` environment variables, and fall back to the debug key otherwise.

Pre-built APKs: [Releases](https://github.com/Jaakkonen/etuilija/releases).
