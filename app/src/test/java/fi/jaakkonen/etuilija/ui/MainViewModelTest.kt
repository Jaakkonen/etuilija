package fi.jaakkonen.etuilija.ui

import androidx.lifecycle.SavedStateHandle
import fi.jaakkonen.etuilija.R
import fi.jaakkonen.etuilija.data.InMemoryStore
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.model.CardProvider
import fi.jaakkonen.etuilija.scan.ScanResult
import org.junit.Assert.*
import org.junit.Test

class MainViewModelTest {
    private val store = InMemoryStore()
    private val repository = LoyaltyCardRepository(store)
    private val savedState = SavedStateHandle()

    private fun viewModel() = MainViewModel(savedState, repository) { ScanResult.NoBarcode }

    private val MainViewModel.s get() = state.value

    @Test
    fun loadsSavedCardsInStoredOrder() {
        repository.saveCardNumber(CardProvider.K_PLUSSA, "6006123456789012")
        repository.saveCardOrder(listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS))
        val vm = viewModel()
        assertEquals(listOf(CardProvider.LIDL_PLUS, CardProvider.K_PLUSSA, CardProvider.S_BONUS), vm.s.cards.map { it.provider })
        assertEquals("6006123456789012", vm.s.card(CardProvider.K_PLUSSA).savedNumber)
        assertTrue(vm.s.hasNfcCard)
    }

    @Test
    fun editAndSaveValidNumber() {
        val vm = viewModel()
        vm.startEditing(CardProvider.S_BONUS)
        vm.updateDraft(CardProvider.S_BONUS, "6004 0712 3456 7890 12")
        assertEquals("600407123456789012", vm.s.card(CardProvider.S_BONUS).draft)
        vm.save(CardProvider.S_BONUS)
        val card = vm.s.card(CardProvider.S_BONUS)
        assertFalse(card.isEditing)
        assertEquals("600407123456789012", card.savedNumber)
        assertEquals("600407123456789012", repository.getCardNumber(CardProvider.S_BONUS))
        assertEquals(R.string.msg_card_saved, vm.s.message?.text)
        assertEquals(MessageKind.SUCCESS, vm.s.message?.kind)
    }

    @Test
    fun invalidNumberIsNotSaved() {
        val vm = viewModel()
        vm.startEditing(CardProvider.K_PLUSSA)
        vm.updateDraft(CardProvider.K_PLUSSA, "123")
        vm.save(CardProvider.K_PLUSSA)
        assertTrue(vm.s.card(CardProvider.K_PLUSSA).isEditing)
        assertEquals("", repository.getCardNumber(CardProvider.K_PLUSSA))
        assertEquals(MessageKind.ERROR, vm.s.message?.kind)
    }

    @Test
    fun draftInputIsBounded() {
        val vm = viewModel()
        vm.startEditing(CardProvider.LIDL_PLUS)
        vm.updateDraft(CardProvider.LIDL_PLUS, "9".repeat(100))
        assertEquals(CardProvider.MAX_INPUT_DIGITS, vm.s.card(CardProvider.LIDL_PLUS).draft?.length)
    }

    @Test
    fun cancelKeepsSavedNumber() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        val vm = viewModel()
        vm.startEditing(CardProvider.LIDL_PLUS)
        vm.updateDraft(CardProvider.LIDL_PLUS, "1")
        vm.cancelEditing(CardProvider.LIDL_PLUS)
        assertNull(vm.s.card(CardProvider.LIDL_PLUS).draft)
        assertEquals("771234567890123456", vm.s.card(CardProvider.LIDL_PLUS).savedNumber)
    }

    @Test
    fun deleteAndUndo() {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123456")
        val vm = viewModel()
        vm.requestLidlQr()
        assertTrue(vm.s.showLidlQr)
        vm.delete(CardProvider.LIDL_PLUS)
        assertFalse(vm.s.showLidlQr)
        assertEquals("", repository.getCardNumber(CardProvider.LIDL_PLUS))
        assertEquals(MessageAction.UNDO_DELETE, vm.s.message?.action)
        vm.undoDelete()
        assertEquals("771234567890123456", repository.getCardNumber(CardProvider.LIDL_PLUS))
        assertEquals("771234567890123456", vm.s.card(CardProvider.LIDL_PLUS).savedNumber)
        // Undo is single-use.
        vm.delete(CardProvider.LIDL_PLUS)
        vm.undoDelete()
        vm.undoDelete()
        assertEquals("771234567890123456", vm.s.card(CardProvider.LIDL_PLUS).savedNumber)
    }

    @Test
    fun requestingQrWithoutLidlCardStartsEditing() {
        val vm = viewModel()
        vm.requestLidlQr()
        assertFalse(vm.s.showLidlQr)
        assertTrue(vm.s.card(CardProvider.LIDL_PLUS).isEditing)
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
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.LIDL_PLUS, CardProvider.S_BONUS), repository.getCardOrder())
        // Moving beyond the edges is a no-op.
        vm.move(CardProvider.K_PLUSSA, -1)
        assertEquals(listOf(CardProvider.K_PLUSSA, CardProvider.LIDL_PLUS), vm.s.configuredCards.map { it.provider })
    }

    @Test
    fun scannedNumberGoesToDraftNotStorage() {
        val vm = viewModel()
        vm.onScanResult(CardProvider.LIDL_PLUS, ScanResult.Decoded("771234567890123456"))
        assertEquals("771234567890123456", vm.s.card(CardProvider.LIDL_PLUS).draft)
        assertEquals("", repository.getCardNumber(CardProvider.LIDL_PLUS))
        assertEquals(R.string.msg_scan_review, vm.s.message?.text)
    }

    @Test
    fun scanErrorsProduceMessages() {
        val vm = viewModel()
        vm.onScanResult(CardProvider.S_BONUS, ScanResult.Decoded("hello"))
        assertEquals(R.string.msg_barcode_no_digits, vm.s.message?.text)
        assertFalse(vm.s.card(CardProvider.S_BONUS).isEditing)
        vm.onScanResult(CardProvider.S_BONUS, ScanResult.Decoded("12345"))
        assertEquals(R.string.msg_scan_invalid, vm.s.message?.text)
        assertEquals("12345", vm.s.card(CardProvider.S_BONUS).draft)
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
        assertFalse(vm.s.card(CardProvider.K_PLUSSA).isEditing)
        vm.onScanResult(CardProvider.K_PLUSSA, ScanResult.TextRecognized("NUMERO\n703240 9001234 56 7"))
        assertEquals("7032409001234567", vm.s.card(CardProvider.K_PLUSSA).draft)
        assertEquals(R.string.msg_ocr_review, vm.s.message?.text)
        assertEquals("", repository.getCardNumber(CardProvider.K_PLUSSA))
        vm.onScanResult(CardProvider.K_PLUSSA, ScanResult.OcrDownloading)
        assertEquals(R.string.msg_ocr_downloading, vm.s.message?.text)
    }

    @Test
    fun cancelledScanClearsPendingTarget() {
        val vm = viewModel()
        vm.beginScan(CardProvider.K_PLUSSA)
        assertTrue(savedState.contains("pending_scan_provider"))
        vm.onImageAvailable(null)
        assertFalse(savedState.contains("pending_scan_provider"))
        assertNull(vm.s.message)
    }

    @Test
    fun failedLaunchReportsError() {
        val vm = viewModel()
        vm.beginScan(CardProvider.K_PLUSSA)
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
    fun paymentDirectoryIsAnsweredOnlyWithAnSEtukorttiWaitingToBeRead() {
        val vm = viewModel()
        assertFalse(vm.s.answersPaymentDirectory)

        repository.saveCardNumber(CardProvider.S_BONUS, "600407123456789012")
        val withCard = viewModel()
        assertTrue(withCard.s.answersPaymentDirectory)

        withCard.onSBonusRead()
        assertFalse(withCard.s.answersPaymentDirectory)
        assertEquals(R.string.msg_s_bonus_read, withCard.s.message?.text)

        withCard.armSBonusTap()
        assertTrue(withCard.s.answersPaymentDirectory)
    }

    @Test
    fun kPlussaAloneNeverTakesOverThePaymentDirectory() {
        repository.saveCardNumber(CardProvider.K_PLUSSA, "7032401234567890")
        assertFalse(viewModel().s.answersPaymentDirectory)
    }

    private val capture = mapOf(
        "SELECT" to "6F098407A00000037900009000",
        "R2.1" to "700CDF66096004071234567890129000",
    )

    @Test
    fun readingThePhysicalCardStoresItsRepliesAndNumber() {
        val vm = viewModel()
        vm.startEditing(CardProvider.S_BONUS)
        vm.requestSBonusCardRead()
        assertTrue(vm.s.sBonusCardReadRequested)

        vm.onSBonusCardRead(capture)
        assertFalse(vm.s.sBonusCardReadRequested)
        assertTrue(vm.s.hasSBonusCapture)
        assertEquals("600407123456789012", vm.s.card(CardProvider.S_BONUS).savedNumber)
        assertEquals(capture, repository.getSBonusCapture())
        assertEquals(R.string.msg_s_card_read, vm.s.message?.text)
        // Survives a restart.
        assertTrue(viewModel().s.hasSBonusCapture)
    }

    @Test
    fun unreadableCardKeepsWaitingAndStoresNothing() {
        val vm = viewModel()
        vm.requestSBonusCardRead()
        vm.onSBonusCardRead(null)
        assertTrue(vm.s.sBonusCardReadRequested)
        assertFalse(vm.s.hasSBonusCapture)
        assertEquals(R.string.msg_s_card_read_failed, vm.s.message?.text)
    }

    @Test
    fun cardTapWithoutARequestIsIgnored() {
        val vm = viewModel()
        vm.onSBonusCardRead(capture)
        assertFalse(vm.s.hasSBonusCapture)
        assertTrue(repository.getSBonusCapture().isEmpty())
    }

    @Test
    fun typingADifferentNumberOrRemovingTheCardDropsTheCapture() {
        val vm = viewModel()
        vm.requestSBonusCardRead()
        vm.onSBonusCardRead(capture)

        vm.startEditing(CardProvider.S_BONUS)
        vm.updateDraft(CardProvider.S_BONUS, "600407999999999999")
        vm.save(CardProvider.S_BONUS)
        assertFalse(vm.s.hasSBonusCapture)
        assertTrue(repository.getSBonusCapture().isEmpty())

        vm.requestSBonusCardRead()
        vm.onSBonusCardRead(capture)
        vm.delete(CardProvider.S_BONUS)
        assertFalse(vm.s.hasSBonusCapture)
        assertTrue(repository.getSBonusCapture().isEmpty())
    }

    @Test
    fun readingAPlussaCardSavesItsNumber() {
        val vm = viewModel()
        vm.startEditing(CardProvider.K_PLUSSA)
        vm.requestPlussaCardRead()
        assertEquals(CardProvider.K_PLUSSA, vm.s.cardReadRequest)

        vm.onPlussaCardRead("7032401234567890")
        assertNull(vm.s.cardReadRequest)
        assertEquals("7032401234567890", vm.s.card(CardProvider.K_PLUSSA).savedNumber)
        assertEquals("7032401234567890", repository.getCardNumber(CardProvider.K_PLUSSA))
        assertEquals(R.string.msg_k_card_read, vm.s.message?.text)
    }

    @Test
    fun cardWithoutAPlussaNumberKeepsWaitingAndSavesNothing() {
        val vm = viewModel()
        vm.requestPlussaCardRead()
        vm.onPlussaCardRead(null)
        vm.onPlussaCardRead("1234")
        assertTrue(vm.s.plussaCardReadRequested)
        assertEquals("", repository.getCardNumber(CardProvider.K_PLUSSA))
        assertEquals(R.string.msg_k_card_read_failed, vm.s.message?.text)
    }

    @Test
    fun plussaTapWithoutARequestIsIgnoredAndCancelStopsReading() {
        val vm = viewModel()
        vm.onPlussaCardRead("7032401234567890")
        assertEquals("", repository.getCardNumber(CardProvider.K_PLUSSA))

        vm.startEditing(CardProvider.K_PLUSSA)
        vm.requestPlussaCardRead()
        vm.cancelEditing(CardProvider.K_PLUSSA)
        assertNull(vm.s.cardReadRequest)
    }
}
