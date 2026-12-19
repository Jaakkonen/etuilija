package fi.jaakkonen.etuilija.ui

import androidx.lifecycle.SavedStateHandle
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.card.CardNumbers
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.data.InMemoryPrefs
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.nfc.PhysicalCard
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
        repository.saveCardNumber(CardProvider.K_PLUSSA, "6006123456789016")
        repository.saveCardOrder(listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS))
        val vm = viewModel()
        assertEquals(listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS), vm.s.cards.map { it.provider })
        assertEquals("6006123456789016", vm.s.card(CardProvider.K_PLUSSA).number)
        assertTrue(vm.s.hasNfcCard)
    }

    @Test
    fun editAndSaveValidNumber() {
        val vm = viewModel()
        vm.startEditing(CardProvider.S_BONUS)
        vm.updateDraft("6004 0712 3456 7890 11")
        assertEquals("600407123456789011", vm.s.editor?.draft)
        assertTrue(vm.s.editor!!.canSave)
        vm.save()
        assertNull(vm.s.editor)
        assertEquals("600407123456789011", vm.s.card(CardProvider.S_BONUS).number)
        assertEquals("600407123456789011", repository.cardNumber(CardProvider.S_BONUS))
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
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123450")
        val vm = viewModel()
        vm.startEditing(CardProvider.LIDL_PLUS)
        assertEquals("771234567890123450", vm.s.editor?.draft)
        assertFalse("Unchanged number cannot be saved again", vm.s.editor!!.canSave)
        vm.updateDraft("1")
        vm.cancelEditing()
        assertNull(vm.s.editor)
        assertEquals("771234567890123450", vm.s.card(CardProvider.LIDL_PLUS).number)
    }

    @Test
    fun deleteAndUndo() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123450")
        val vm = viewModel()
        vm.requestLidlQr()
        assertTrue(vm.s.showLidlQr)
        vm.delete(CardProvider.LIDL_PLUS)
        assertFalse(vm.s.showLidlQr)
        assertEquals("", repository.cardNumber(CardProvider.LIDL_PLUS))
        assertEquals(MessageAction.UNDO_DELETE, vm.s.message?.action)
        vm.undoDelete()
        assertEquals("771234567890123450", repository.cardNumber(CardProvider.LIDL_PLUS))
        assertEquals("771234567890123450", vm.s.card(CardProvider.LIDL_PLUS).number)
        // Undo is single-use.
        vm.delete(CardProvider.LIDL_PLUS)
        vm.undoDelete()
        vm.undoDelete()
        assertEquals("771234567890123450", vm.s.card(CardProvider.LIDL_PLUS).number)
    }

    @Test
    fun deletingTheEditedCardClosesTheEditor() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123450")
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
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123450")
        repository.saveCardNumber(CardProvider.K_PLUSSA, "7032401234567896")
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
        vm.onScanResult(CardProvider.LIDL_PLUS, ScanResult.Decoded("771234567890123450"))
        assertEquals(CardProvider.LIDL_PLUS, vm.s.editor?.provider)
        assertEquals("771234567890123450", vm.s.editor?.draft)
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
        vm.onScanResult(CardProvider.K_PLUSSA, ScanResult.TextRecognized("NUMERO\n703240 1234567 89 6"))
        assertEquals("7032401234567896", vm.s.editor?.draft)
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

    private fun WalletViewModel.readingCard(provider: CardProvider) = apply {
        startEditing(provider)
        requestCardRead()
    }

    @Test
    fun readingAnSEtukorttiSavesItsNumber() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        assertEquals(CardProvider.S_BONUS, vm.s.cardReadRequest)

        vm.onCardTapped(PhysicalCard(CardProvider.S_BONUS, "600407123456789011"))
        assertNull(vm.s.cardReadRequest)
        assertNull(vm.s.editor)
        assertEquals("600407123456789011", vm.s.card(CardProvider.S_BONUS).number)
        assertEquals("600407123456789011", repository.cardNumber(CardProvider.S_BONUS))
        assertEquals(R.string.msg_card_saved, vm.s.message?.text)
    }

    @Test
    fun invalidSEtukorttiNumberIsRejectedAndStoresNothing() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        vm.onCardTapped(PhysicalCard(CardProvider.S_BONUS, "1234"))
        assertEquals(CardProvider.S_BONUS, vm.s.cardReadRequest)
        assertEquals("", repository.cardNumber(CardProvider.S_BONUS))
        assertEquals(R.string.msg_s_card_read_failed, vm.s.message?.text)
    }

    @Test
    fun unreadableCardKeepsWaitingAndStoresNothing() {
        val vm = viewModel().readingCard(CardProvider.S_BONUS)
        vm.onCardTapped(null)
        assertEquals(CardProvider.S_BONUS, vm.s.cardReadRequest)
        assertEquals("", repository.cardNumber(CardProvider.S_BONUS))
        assertEquals(R.string.msg_s_card_read_failed, vm.s.message?.text)
    }

    @Test
    fun cardTapWithoutARequestIsIgnored() {
        val vm = viewModel()
        vm.onCardTapped(PhysicalCard(CardProvider.S_BONUS, "600407123456789011"))
        vm.onCardTapped(PhysicalCard(CardProvider.K_PLUSSA, "7032401234567896"))
        assertEquals("", repository.cardNumber(CardProvider.S_BONUS))
        assertEquals("", repository.cardNumber(CardProvider.K_PLUSSA))
        assertNull(vm.s.message)
    }

    @Test
    fun cardForAnotherProgrammeIsRefused() {
        val vm = viewModel().readingCard(CardProvider.K_PLUSSA)
        vm.onCardTapped(PhysicalCard(CardProvider.S_BONUS, "600407123456789011"))
        assertEquals("", repository.cardNumber(CardProvider.S_BONUS))
        assertEquals(R.string.msg_k_card_read_failed, vm.s.message?.text)
        assertEquals(CardProvider.K_PLUSSA, vm.s.cardReadRequest)
    }

    @Test
    fun cardsWithoutNfcCannotBeRead() {
        val vm = viewModel().readingCard(CardProvider.LIDL_PLUS)
        assertNull(vm.s.cardReadRequest)
    }

    @Test
    fun readingAPlussaCardSavesItsNumber() {
        val vm = viewModel().readingCard(CardProvider.K_PLUSSA)
        assertEquals(CardProvider.K_PLUSSA, vm.s.cardReadRequest)

        vm.onCardTapped(PhysicalCard(CardProvider.K_PLUSSA, "7032401234567896"))
        assertNull(vm.s.cardReadRequest)
        assertEquals("7032401234567896", vm.s.card(CardProvider.K_PLUSSA).number)
        assertEquals("7032401234567896", repository.cardNumber(CardProvider.K_PLUSSA))
        assertEquals(R.string.msg_card_saved, vm.s.message?.text)
    }

    @Test
    fun invalidPlussaNumberKeepsWaitingAndSavesNothing() {
        val vm = viewModel().readingCard(CardProvider.K_PLUSSA)
        vm.onCardTapped(PhysicalCard(CardProvider.K_PLUSSA, "1234"))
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
