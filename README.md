# Etuilija

**Etuilija** is an open-source, lightweight, passive loyalty card emulation and management application for Android.

It enables registering Finnish retail loyalty perks (S-Etukortti, K-Plussa, Lidl Plus) seamlessly at checkout without opening heavy banking or chain apps.

---

## Features

- **S-Etukortti (NFC / HCE):** Emulates S-Etukortti in the background via Android Host Card Emulation (`HostApduService`). Declared in `category="other"`, allowing it to run passively in the background without displacing Google Wallet / Google Pay as your default contactless payment method.
- **K-Plussa (NFC / HCE):** Emulates K-Plussa concurrently from the exact same background service without collisions.
- **Lidl Plus (QR Code):**
  - High-contrast 2D QR code generator formatted for retail optical scanners.
  - Import via image/screenshot from gallery.
  - Import via camera snapshot.
  - Manual 18-digit card code entry.
  - Quick Settings tile opens the QR code directly.
- **Barcode import:** Scan the barcode on a physical card with the camera (full-resolution capture, no camera permission needed) or from an image. Scanned numbers are placed in the editor for review instead of being saved blindly.
- **Modern Material 3 UI:** Built using Jetpack Compose with Material You (Dynamic Colors) and dark/light theme support. Live NFC status (off / unsupported / ready) with a shortcut to NFC settings, inline validation with specific error messages, undoable removal, card reordering, haptic feedback and TalkBack support (headings, custom reorder actions, readable card numbers).
- **Bilingual Localization:** Fully localized in English and Finnish, automatically adapting to the system locale.
- **Minimal Dependencies:** Zero tracking, zero analytics, zero ad SDKs. QR operations run on pure ZXing Core.

---

## How Passive NFC Emulation Works

1. Enter your card numbers once into Etuilija (found on the reverse side of your physical cards under the barcode: S-Etukortti begins with `600407...`, K-Plussa begins with `6006...`).
2. After this, you **never need to open the app again at checkout**.
3. Ensure NFC is enabled and your device screen backlight is on (or phone unlocked).
4. Tap the phone against the store terminal:
   - At S-Group terminals (Prisma, S-Market), the terminal selects S-Bonus AID (`A0000003790000`) and reads the customer ID in record SFI 2.
   - At K-Group terminals (K-Citymarket, K-Market), the terminal selects K-Plussa AID (`A0000007090100`).
   - The terminal registers your loyalty points, beeps "Bonus / Plussa OK", and proceeds to standard EMV payment via Google Wallet.

---

## Screenshots

| Main Loyalty Hub | Lidl Plus QR Generator |
| :---: | :---: |
| ![Main Screen](docs/screenshots/main_screen.png) | ![Lidl Plus QR](docs/screenshots/lidl_qr_dialog.png) |

---

## Testing

The project includes unit, integration, and property-based test suites:
- `ApduProtocolTest`: Unit tests for APDU frames, AID recognition, BCD card payload generation and TLV length consistency.
- `ApduCommandProcessorTest`: Session tests for the HCE state machine, plus properties that arbitrary APDUs and malformed stored numbers never crash the service.
- `HceFlowIntegrationTest`: End-to-end integration tests simulating terminal ISO 7816-4 sessions (PPSE, SELECT AID, READ RECORD SFI 1 & SFI 2).
- `CardProviderPropertyTest`, `CardOrderPropertyTest`, `CardFormatterPropertyTest`, `HexPropertyTest`: jqwik property tests for validation, barcode number extraction, card ordering, masking, input offset mapping and hex encoding.
- `LoyaltyCardRepositoryTest`, `MainViewModelTest`: Storage and UI state logic (edit / save / undo / reorder / scan results) on the JVM.
- `QrUtilsTest`: QR generation and round-trip decoding (including inverted codes).

Run tests:
```bash
./gradlew test
```

---

## Building & Releases

Compile APKs:
```bash
./gradlew assembleRelease
```
Generated APKs are located at `app/build/outputs/apk/release/app-release.apk`.
Pre-built binaries are also available on [GitHub Releases](https://github.com/Jaakkonen/etuilija/releases).
