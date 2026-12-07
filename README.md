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

## Code layout

Packages under `app/src/main/java/fi/jaakkonen/etuilija/`, lower layers first. A package only uses the ones above it.

| Package | What it holds |
|---|---|
| `card` | The programmes (`CardProvider`), number validation and extraction, card order. Pure Kotlin. |
| `nfc/apdu` | ISO 7816 building blocks: hex, BER-TLV, command APDUs, status words, `CardChannel`. Knows nothing about loyalty cards. |
| `nfc/sbonus`, `nfc/plussa` | Each programme's bytes (AIDs, FCIs, records) and the reader for its physical card. `SBonusCapture` is what is read from a user's own S-Etukortti. |
| `data` | `LoyaltyCardRepository`, which owns the storage format and the rules about what is stored together. |
| `hce` | Card emulation: `LoyaltyCardEmulator` routes a terminal's commands to the emulated applications; `UnifiedLoyaltyHceService` is the Android entry point. |
| `nfc` | NFC while the app is open (`ForegroundNfc`: reader mode, preferred service, NFC status) and `PhysicalCard`, the result of reading a card. |
| `barcode`, `scan` | QR encoding, barcode decoding, and reading a number from a photo or screenshot (with OCR). |
| `ui` | Compose screens and `WalletViewModel`. |

`MainActivity`, `hce.UnifiedLoyaltyHceService` and `tile.LidlQrTileService` are registered with the system by class name, so they keep their names and packages.

Texts are in English (`res/values`) and Finnish (`res/values-fi`). `TranslationsTest` fails if a text lacks a translation or its placeholders differ. To add a language, add its `values-xx` folder, `res/xml/locales_config.xml` and `resourceConfigurations` in `app/build.gradle.kts`.

The HCE tests in `app/src/test/.../hce` replay recorded terminal sessions byte for byte. Run them after any change to emulated bytes.

Release builds are signed with the key in `signing/keystore.properties` (git-ignored) or the `ETUILIJA_KEYSTORE*` environment variables, and fall back to the debug key otherwise.

Pre-built APKs: [Releases](https://github.com/Jaakkonen/etuilija/releases).
