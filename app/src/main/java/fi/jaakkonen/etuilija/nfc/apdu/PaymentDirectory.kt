package fi.jaakkonen.etuilija.nfc.apdu

/** EMV payment system directory names, as hex. */
object PaymentDirectory {
    /** "1PAY.SYS.DDF01", the contact-style directory; K-Group terminals read Plussa from it. */
    const val PSE = "315041592E5359532E4444463031"
}
