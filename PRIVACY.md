# Privacy policy

*Last updated: 19 December 2026*

Etuilija is a loyalty card wallet developed by Jaakko Sirén as an open source hobby project. This policy covers the Etuilija Android app.

## Summary

Etuilija itself does not collect, share or sell any personal data. The app has no internet permission, no accounts, no ads and no analytics of its own. The only exception is Google's text recognition component, described below.

## Data the app handles

- **Card numbers.** The S-Etukortti, K-Plussa and Lidl Plus numbers you add are stored only on your phone. Etuilija sends them only when you choose to use a card: over NFC to a checkout card reader you hold your phone against, or as a QR code on your screen.
- **Physical cards.** When you tap a physical loyalty card to add it, the app reads that card's number over NFC and stores nothing else.
- **Photos and camera images.** When you scan a code or pick a screenshot, the image is processed on your phone to find the barcode, QR code or card number. A photo taken with the camera stays in the app's private cache until the next scan replaces it or Android clears the cache. Images are never uploaded anywhere.

## Third parties

- **Text recognition.** Reading card numbers from images uses Google's ML Kit text recognition on your phone. The recognition model is downloaded and kept up to date by Google Play services, not by Etuilija. According to [Google's ML Kit documentation](https://developers.google.com/ml-kit/android-data-disclosure), ML Kit may send Google diagnostics and usage data: device model and OS version, app package name and version, performance metrics, error codes, the size and format of the processed input, and a device identifier. ML Kit's documentation does not list images or recognized text among this data. Google Play services is covered by [Google's privacy policy](https://policies.google.com/privacy).
- **Android backup.** If Android backup is turned on, Android may include Etuilija's stored cards in your device backup. This is controlled by your phone's backup settings and your Google account.

## Deleting your data

Delete a card in the app, clear Etuilija's storage in Android settings, or uninstall the app.

## Children

Etuilija is not directed at children.

## Changes

Changes to this policy are published in this file in the project repository, where the [change history](https://github.com/Jaakkonen/etuilija/commits/main/PRIVACY.md) is public.

## Contact

Email <etuilija@lim.fi>, or open an issue at <https://github.com/Jaakkonen/etuilija/issues>.
