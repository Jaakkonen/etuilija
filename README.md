# Etuilija

Finnish loyalty cards on Android, without the chain apps.

- **S-Etukortti, K-Plussa** – emulated over NFC (HCE) in the background. Tap the phone at checkout; Google Wallet stays the default for payment.
- **Lidl Plus** – QR code for the checkout scanner, also from a Quick Settings tile.

Add a number by typing it or scanning the card's barcode. No tracking, no network access.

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

Pre-built APKs: [Releases](https://github.com/Jaakkonen/etuilija/releases).
