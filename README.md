# Etuilija

**Etuilija** on avoimen lähdekoodin kevyt ja passiivinen kanta-asiakaskorttien emulointi- ja hallintasovellus Androidille.

Sovellus mahdollistaa suomalaisten päivittäistavarakauppojen kanta-asiakasetujen rekisteröinnin ilman raskaiden pankki- ja kauppasovellusten jatkuvaa avaamista kassalla.

---

## Ominaisuudet

- **S-Etukortti (NFC / HCE):** Emuloi S-Etukorttia taustalla Androidin Host Card Emulation -rajapinnan (`HostApduService`) kautta. Rekisteröity kategoriaan `other`, joten se toimii automaattisesti taustalla ilman, että Google Walletia / Google Payta tarvitsee vaihtaa pois oletusmaksutavasta.
- **K-Plussa (NFC / HCE):** Emuloi K-Plussaa samanaikaisesti samasta taustapalvelusta ilman ristiriitoja.
- **Lidl Plus (QR-koodi):**
  - Luo tarkan, korkeakontrastisen QR-koodin kassapäätteen 2D-lukijaa varten.
  - Tuonti valmiista kuvasta / kuvakaappauksesta (galleria).
  - Tuonti kameralla ottamalla kuva koodista.
  - Manuaalinen syöttö näppäimistöllä.
- **Moderni Material 3 UI:** Toteutettu Jetpack Composella, tukee dynaamisia teemoja (Material You / Dynamic Colors) ja tummaa/vaaleaa tilaa.
- **Minimaaliset riippuvuudet:** Ei mainoskirjastoja, analytiikkaa tai taustaseurantaa. QR-koodit käsitellään puhtaalla ZXing-kirjastolla.

---

## Miten NFC-emulointi toimii?

1. Syötä kanta-asiakaskorttisi numero kerran Etuilija-sovellukseen (löytyy fyysisen kortin taustapuolelta viivakoodin alta: S-Etukortti alkaa `600407...` ja K-Plussa `6006...`).
2. Tämän jälkeen sovellusta **ei tarvitse enää avata kassalla**.
3. Varmista, että puhelimen NFC on päällä ja näytössä on taustavalo herätettynä (tai lukitus avattuna).
4. Vie puhelin kaupan maksupäätteelle:
   - S-ryhmän päätteellä puhelin vastaa S-Bonus AID:hen (`A0000003790000`) ja lähettää jäsennumeron SFI 2 -tietueessa.
   - K-ryhmän päätteellä puhelin vastaa Plussa AID:hen (`A0000007090100`).
   - Tämän jälkeen maksupääte kuittaa edun rekisteröidyksi ja siirtyy normaaliin lähimaksuun Google Walletin kautta.

---

## Testit

Projektissa on kattavat yksikkö-, integraatio- ja ominaisuuspohjaiset (property-based) testit:
- `ApduProtocolTest`: APDU-kehysten, AID-tunnisteiden ja BCD-enkoodauksen yksikkötestit.
- `HceFlowIntegrationTest`: Päätteen monivaiheisten ISO 7816-4 APDU -dialogien (SELECT AID, PPSE, READ RECORD SFI 1 & SFI 2) integraatiotestit.
- `CardProviderPropertyTest`: Jqwik-pohjaiset generatiiviset ominaisuustestit (1000 iteraatiota per sääntö).
- `QrUtilsTest`: QR-koodin luonti- ja purkumatriisin testit.

Aja testit komennolla:
```bash
./gradlew test
```

## Käännös

Käännä APK:t komennolla:
```bash
./gradlew assembleRelease
```
Valmiit APK-paketit löytyvät hakemistosta `app/build/outputs/apk/`.
