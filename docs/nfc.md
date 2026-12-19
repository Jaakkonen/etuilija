# NFC protocols

How checkout terminals read loyalty cards over NFC. APDUs are hex; responses include the status word.

## K-Plussa

The terminal sends one command and takes the number from the reply:

```
SELECT 1PAY.SYS.DDF01   00 A4 04 00 0E 315041592E5359532E4444463031 [00]
```

```
6F                      FCI
  84  1PAY.SYS.DDF01
  A5
    88    01
    5F2D  "fi"
    9F11  01
    BF0C
      DF02  0246
      DF47  800101
      DF4A  card number, BCD (odd length left-padded with 0)
9000
```

- Mobile card numbers start with `70`, physical ones with `60`; at most 16 digits.
- Plastic K-Plussa cards have no chip. The number can be read only from a phone that emulates the card.

## S-Etukortti

Bonus application, AID `A0000003790000`.

| Terminal | Card |
|---|---|
| `SELECT A000000077010800070000FE00000100` | `6A82` (not present) |
| `SELECT A0000003790000` | FCI below |
| `READ RECORD` SFI 1, record 1: `00B2010C00` | `70 0C DF66 09 <number>` `9000` |
| `READ RECORD` SFI 1, record 2: `00B2020C00` | `6A83` |
| `SELECT A0000003790000` | FCI |
| `READ RECORD` SFI 3, record 1: `00B2011C00` | `70 17 DF74 14 0101 00…00` `9000` |
| `READ RECORD` SFI 3, record 2: `00B2021C00` | `6A83` |

```
6F                      FCI
  84  A0000003790000
  A5
    50    "BONUS"
    9F38  9F1A02        PDOL, ignored by the terminal
    BF0C
      DF65  02
9000
```

- The number in `DF66` is 9 bytes of BCD, right-padded with `F`: at most 18 digits, starting with `600`.
- Physical cards, including combined payment cards, carry the same application and record.

## Android card emulation

- Both AIDs go in one `other` category AID group, so the emulated cards work alongside the default payment app.
- Payment apps use `2PAY.SYS.DDF01` (PPSE), so claiming `1PAY.SYS.DDF01` does not interfere with payments.
