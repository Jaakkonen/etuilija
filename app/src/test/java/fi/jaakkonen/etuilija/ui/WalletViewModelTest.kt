package fi.jaakkonen.etuilija.ui

import androidx.lifecycle.SavedStateHandle
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.card.CardNumbers
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.data.InMemoryPrefs
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.nfc.PhysicalCard
import fi.jaakkonen.etuilija.nfc.sbonus.SBonusCapture
import fi.jaakkonen.etuilija.scan.ScanResult
import org.junit.Assert.*
import org.junit.Test

class WalletViewModelTest {
    private val store = InMemoryPrefs()
    private val repository = LoyaltyCardRepository(store)
    private val savedState = SavedStateHandle()

    private fun viewModel() = WalletViewModel(savedState, repository) { ScanResult.NoBarcode }

    private val WalletViewModel.s get() = state.value

    @Test
    fun loadsSavedCardsInStoredOrder() {
        repository.saveCardNumber(CardProvider.K_PLUSSA, "6006123456789012")
        repository.saveCardOrder(listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS))
        val vm = viewModel()
        assertEquals(listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS), vm.s.cards.map { it.provider })
        assertEquals("6006123456789012", vm.s.card(CardProvider.K_PLUSSA).number)
        assertTrue(vm.s.hasNfcCard)
    }

    @Test
    fun editAndSaveValidNumber() {
        val vm = viewModel()
        vm.startEditing(CardProvider.S_BONUS)
        vm.updateDraft("6004 0712 3456 7890 12")
        assertEquals("600407123456789012", vm.s.editor?.draft)
        assertTrue(vm.s.editor!!.canSave)
        vm.save()
        assertNull(vm.s.editor)
        assertEquals("600407123456789012", vm.s.card(CardProvider.S_BONUS).number)
        assertEquals("600407123456789012", repository.cardNumber(CardProvider.S_BONUS))
        assertEquals(R.string.msg_card_saved, vm.s.message?.text)
        assertEquals(MessageKind.SUCCESS, vm.s.message?.kind)
    }

    @Test
    fun invalidNumberIsNotSaved() {
        val vm = viewModel()
        vm.startEditing(CardProvider.K_PLUSSA)
        vm.updateDraft("123")
        vm.save()
        assertNotNull(vm.s.editor)
        assertEquals("", repository.cardNumber(CardProvider.K_PLUSSA))
        assertEquals(MessageKind.ERROR, vm.s.message?.kind)
    }

    @Test
    fun draftInputIsBounded() {
        val vm = viewModel()
        vm.startEditing(CardProvider.LIDL_PLUS)
        vm.updateDraft("9".repeat(100))
        assertEquals(CardNumbers.MAX_INPUT_DIGITS, vm.s.editor?.draft?.length)
    }

    @Test
    fun cancelKeepsSavedNumber() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        val vm = viewModel()
        vm.startEditing(CardProvider.LIDL_PLUS)
        assertEquals("771234567890123456", vm.s.editor?.draft)
        assertFalse("Unchanged number cannot be saved again", vm.s.editor!!.canSave)
        vm.updateDraft("1")
        vm.cancelEditing()
        assertNull(vm.s.editor)
        assertEquals("771234567890123456", vm.s.card(CardProvider.LIDL_PLUS).number)
    }

    @Test
    fun deleteAndUndo() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        val vm = viewModel()
        vm.requestLidlQr()
        assertTrue(vm.s.showLidlQr)
        vm.delete(CardProvider.LIDL_PLUS)
        assertFalse(vm.s.showLidlQr)
        assertEquals("", repository.cardNumber(CardProvider.LIDL_PLUS))
        assertEquals(MessageAction.UNDO_DELETE, vm.s.message?.action)
        vm.undoDelete()
        assertEquals("771234567890123456", repository.cardNumber(CardProvider.LIDL_PLUS))
        assertEquals("771234567890123456", vm.s.card(CardProvider.LIDL_PLUS).number)
        // Undo is single-use.
        vm.delete(CardProvider.LIDL_PLUS)
        vm.undoDelete()
        vm.undoDelete()
        assertEquals("771234567890123456", vm.s.card(CardProvider.LIDL_PLUS).number)
    }

    @Test
    fun deletingTheEditedCardClosesTheEditor() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        val vm = viewModel()
        vm.startEditing(CardProvider.LIDL_PLUS)
        vm.delete(CardProvider.LIDL_PLUS)
        assertNull(vm.s.editor)
    }

    @Test
    fun requestingQrWithoutLidlCardStartsEditing() {
        val vm = viewModel()
        vm.requestLidlQr()
        assertFalse(vm.s.showLidlQr)
        assertEquals(CardProvider.LIDL_PLUS, vm.s.editor?.provider)
        assertEquals(R.string.msg_lidl_not_set, vm.s.message?.text)
    }

    @Test
    fun lidlComesFirstByDefault() {
        val vm = viewModel()
        assertEquals(CardProvider.LIDL_PLUS, vm.s.cards.first().provider)
        assertTrue(vm.s.configuredCards.isEmpty())
        assertEquals(3, vm.s.unconfiguredCards.size)
    }

    @Test
    fun moveReordersConfiguredCardsAndPersists() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        repository.saveCardNumber(CardProvider.K_PLUSSA, "7032409001234567")
        val vm = viewModel()
        assertEquals(listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA), vm.s.configuredCards.map { it.provider })
        // K-Plussa jumps over the hidden, unconfigured S-Etukortti in a single step.
        vm.move(CardProvider.K_PLUSSA, -1)
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.LIDL_PLUS), vm.s.configuredCards.map { it.provider })
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.LIDL_PLUS, CardProvider.S_BONUS), repository.cardOrder())
        // Moving beyond the edges is a no-op.
        vm.move(CardProvider.K_PLUSSA, -1)
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.LIDL_PLUS), vm.s.configuredCards.map { it.provider })
    }

    // --- Scanning ------------------------------------------------------------------------------

    @Test
    fun scannedNumberGoesToDraftNotStorage() {
        val vm = viewModel()
        vm.onScanResult(CardProvider.LIDL_PLUS, ScanResult.Decoded("771234567890123456"))
        assertEquals(CardProvider.LIDL_PLUS, vm.s.editor?.provider)
        assertEquals("771234567890123456", vm.s.editor?.draft)
        assertEquals("", repository.cardNumber(CardProvider.LIDL_PLUS))
        assertEquals(R.string.msg_scan_review, vm.s.message?.text)
    }

    @Test
    fun scanErrorsProduceMessages() {
        val vm = viewModel()
        vm.onScanResult(CardProvider.S_BONUS, ScanResult.Decoded("hello"))
        assertEquals(R.string.msg_barcode_no_digits, vm.s.message?.text)
        assertNull(vm.s.editor)
        vm.onScanResult(CardProvider.S_BONUS, ScanResult.Decoded("12345"))
        assertEquals(R.string.msg_scan_invalid, vm.s.message?.text)
        assertEquals("12345", vm.s.editor?.draft)
        vm.onScanResult(CardProvider.S_BONUS, ScanResult.NoBarcode)
        assertEquals(R.string.msg_no_barcode, vm.s.message?.text)
        vm.onScanResult(CardProvider.S_BONUS, ScanResult.ImageError)
        assertEquals(R.string.msg_image_error, vm.s.message?.text)
    }

    @Test
    fun recognizedTextFillsDraftOnlyWithValidNumber() {
        val vm = viewModel()
        vm.onScanResult(CardProvider.K_PLUSSA, ScanResult.TextRecognized("12:00\nVersio 2.4.4"))
        assertEquals(R.string.msg_no_number, vm.s.message?.text)
        assertNull(vm.s.editor)
        vm.onScanResult(CardProvider.K_PLUSSA, ScanResult.TextRecognized("NUMERO\n703240 9001234 56 7"))
        assertEquals("7032409001234567", vm.s.editor?.draft)
        assertEquals(R.string.msg_ocr_review, vm.s.message?.text)
        assertEquals("", repository.cardNumber(CardProvider.K_PLUSSA))
        vm.onScanResult(CardProvider.K_PLUSSA, ScanResult.OcrDownloading)
        assertEquals(R.string.msg_ocr_downloading, vm.s.message?.text)
    }

    @Test
    fun cancelledScanClearsPendingTarget() {
        val vm = viewModel()
        vm.startEditing(CardProvider.K_PLUSSA)
        vm.beginScan()
        assertTrue(savedState.contains("pending_scan_provider"))
        vm.onImageAvailable(null)
        assertFalse(savedState.contains("pending_scan_provider"))
        assertNull(vm.s.message)
    }

    @Test
    fun failedLaunchReportsError() {
        val vm = viewModel()
        vm.startEditing(CardProvider.K_PLUSSA)
        vm.beginScan()
        vm.scanLaunchFailed(ScanSource.CAMERA)
        assertEquals(R.string.msg_no_camera_app, vm.s.message?.text)
        assertFalse(savedState.contains("pending_scan_provider"))
    }

    @Test
    fun messageShownClearsOnlyMatchingMessage() {
        val vm = viewModel()
        vm.requestLidlQr()
        val first = vm.s.message!!
        vm.onScanResult(CardProvider.S_BONUS, ScanResult.NoBarcode)
        vm.messageShown(first.id)
        assertNotNull(vm.s.message)
        vm.messageShown(vm.s.message!!.id)
        assertNull(vm.s.message)
    }

    @Test
    fun terminalReadingTheSEtukorttiIsConfirmed() {
        val vm = viewModel()
        vm.onTerminalRead(CardProvider.S_BONUS)
        assertEquals(R.string.msg_s_bonus_read, vm.s.message?.text)
    }

    // --- Reading a physical card ---------------------------------------------------------------

    private val capture = SBonusCapture.decode("SELECT=6F098407A00000037900009000;R2.1=700CDF66096004071234567890129000")!!

    private fun WalletViewModel.readingCard(provider: CardProvider) = apply {
        startEditing(provider)
        requestCardRead()
    }

    @Test
    fun readingThePhysicalCardStoresItsRepliesAndNumber() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        assertEquals(CardProvider.S_BONUS, vm.s.cardReadRequest)

        vm.onCardTapped(PhysicalCard.SBonus(capture))
        assertNull(vm.s.cardReadRequest)
        assertNull(vm.s.editor)
        assertTrue(vm.s.hasSBonusCapture)
        assertEquals("600407123456789012", vm.s.card(CardProvider.S_BONUS).number)
        assertEquals(capture, repository.sBonusCapture())
        assertEquals(R.string.msg_s_card_read, vm.s.message?.text)
        // Survives a restart.
        assertTrue(viewModel().s.hasSBonusCapture)
    }

    @Test
    fun cardWithoutANumberIsStoredAndTheEditorStaysOpen() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        vm.onCardTapped(PhysicalCard.SBonus(SBonusCapture.decode("SELECT=6F009000;R1.1=70009000")!!))
        assertTrue(vm.s.hasSBonusCapture)
        assertNull(vm.s.cardReadRequest)
        assertEquals(CardProvider.S_BONUS, vm.s.editor?.provider)
        assertEquals(R.string.msg_s_card_read_no_number, vm.s.message?.text)
    }

    @Test
    fun unreadableCardKeepsWaitingAndStoresNothing() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        vm.onCardTapped(null)
        assertEquals(CardProvider.S_BONUS, vm.s.cardReadRequest)
        assertFalse(vm.s.hasSBonusCapture)
        assertEquals(R.string.msg_s_card_read_failed, vm.s.message?.text)
    }

    @Test
    fun cardTapWithoutARequestIsIgnored() {
        val vm = viewModel()
        vm.onCardTapped(PhysicalCard.SBonus(capture))
        vm.onCardTapped(PhysicalCard.Plussa("7032401234567890"))
        assertFalse(vm.s.hasSBonusCapture)
        assertNull(repository.sBonusCapture())
        assertEquals("", repository.cardNumber(CardProvider.K_PLUSSA))
        assertNull(vm.s.message)
    }

    @Test
    fun cardForAnotherProgrammeIsRefused() {
        val vm = viewModel().readingCard(CardProvider.K_PLUSSA)
        vm.onCardTapped(PhysicalCard.SBonus(capture))
        assertNull(repository.sBonusCapture())
        assertEquals(R.string.msg_k_card_read_failed, vm.s.message?.text)
        assertEquals(CardProvider.K_PLUSSA, vm.s.cardReadRequest)
    }

    @Test
    fun cardsWithoutNfcCannotBeRead() {
        val vm = viewModel().readingCard(CardProvider.LIDL_PLUS)
        assertNull(vm.s.cardReadRequest)
    }

    @Test
    fun typingADifferentNumberOrRemovingTheCardDropsTheCapture() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        vm.onCardTapped(PhysicalCard.SBonus(capture))

        vm.startEditing(CardProvider.S_BONUS)
        vm.updateDraft("600407999999999999")
        vm.save()
        assertFalse(vm.s.hasSBonusCapture)
        assertNull(repository.sBonusCapture())

        vm.readingCard(CardProvider.S_BONUS)
        vm.onCardTapped(PhysicalCard.SBonus(capture))
        vm.delete(CardProvider.S_BONUS)
        assertFalse(vm.s.hasSBonusCapture)
        assertNull(repository.sBonusCapture())
    }

    @Test
    fun undoingTheRemovalRestoresTheCapture() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        vm.onCardTapped(PhysicalCard.SBonus(capture))
        vm.delete(CardProvider.S_BONUS)
        vm.undoDelete()
        assertTrue(vm.s.hasSBonusCapture)
        assertEquals(capture, repository.sBonusCapture())
        assertEquals("600407123456789012", vm.s.card(CardProvider.S_BONUS).number)
    }

    @Test
    fun readingAPlussaCardSavesItsNumber() {
        val vm = viewModel().readingCard(CardProvider.K_PLUSSA)
        assertEquals(CardProvider.K_PLUSSA, vm.s.cardReadRequest)

        vm.onCardTapped(PhysicalCard.Plussa("7032401234567890"))
        assertNull(vm.s.cardReadRequest)
        assertEquals("7032401234567890", vm.s.card(CardProvider.K_PLUSSA).number)
        assertEquals("7032401234567890", repository.cardNumber(CardProvider.K_PLUSSA))
        assertEquals(R.string.msg_k_card_read, vm.s.message?.text)
    }

    @Test
    fun invalidPlussaNumberKeepsWaitingAndSavesNothing() {
        val vm = viewModel().readingCard(CardProvider.K_PLUSSA)
        vm.onCardTapped(PhysicalCard.Plussa("1234"))
        assertEquals(CardProvider.K_PLUSSA, vm.s.cardReadRequest)
        assertEquals("", repository.cardNumber(CardProvider.K_PLUSSA))
        assertEquals(R.string.msg_k_card_read_failed, vm.s.message?.text)
    }

    @Test
    fun cancellingStopsReading() {
        val vm = viewModel().readingCard(CardProvider.K_PLUSSA)
        vm.cancelCardRead()
        assertNull(vm.s.cardReadRequest)
        assertNotNull(vm.s.editor)

        vm.requestCardRead()
        vm.cancelEditing()
        assertNull(vm.s.cardReadRequest)
    }
}
