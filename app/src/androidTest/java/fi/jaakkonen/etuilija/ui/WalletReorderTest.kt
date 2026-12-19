package fi.jaakkonen.etuilija.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.jaakkonen.etuilija.card.CardProvider
import fi.jaakkonen.etuilija.data.LoyaltyCardRepository
import fi.jaakkonen.etuilija.scan.ScanResult
import fi.jaakkonen.etuilija.ui.theme.EtuilijaTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalletReorderTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var repository: LoyaltyCardRepository
    private val original = listOf(CardProvider.LIDL_PLUS, CardProvider.S_BONUS)
    private fun viewModel() = WalletViewModel(SavedStateHandle(), repository) { ScanResult.NoBarcode }
    private val WalletViewModel.order get() = state.value.configuredCards.map { it.provider }

    @Before
    fun setUp() {
        val prefs = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("wallet_reorder_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        repository = LoyaltyCardRepository(prefs)
    }

    @Test
    fun dropChangesRenderedOrderAndSurvivesFreshViewModel() {
        val wallet = showWallet()
        dragLidl(cancelDrag = false)
        val reversed = original.reversed()
        assertEquals(reversed, wallet.order)
        assertEquals(reversed, viewModel().order)
        assertTrue(card("S-Etukortti").getUnclippedBoundsInRoot().top < card("Lidl Plus").getUnclippedBoundsInRoot().top)
        assertFalse(wallet.state.value.showLidlQr)
    }

    @Test
    fun cancelledDragRestoresOrderAndOrdinaryTapStillOpensQr() {
        val wallet = showWallet()
        dragLidl(cancelDrag = true)
        assertEquals(original, wallet.order)
        assertEquals(original, viewModel().order)
        assertTrue(card("Lidl Plus").getUnclippedBoundsInRoot().top < card("S-Etukortti").getUnclippedBoundsInRoot().top)
        assertFalse(wallet.state.value.showLidlQr)
        card("Lidl Plus").performTouchInput { click() }
        compose.runOnIdle { assertTrue(wallet.state.value.showLidlQr) }
    }

    @Test
    fun stationaryLongPressDoesNotActivateCard() {
        val wallet = showWallet()
        card("Lidl Plus").performTouchInput { longClick() }
        compose.runOnIdle {
            assertFalse(wallet.state.value.showLidlQr)
            assertEquals(original, wallet.order)
        }
    }

    @Test
    fun quickSwipeScrollsWithoutReordering() {
        val wallet = showWallet(height = 360.dp)
        val lidl = card("Lidl Plus")
        val originalTop = lidl.getUnclippedBoundsInRoot().top
        lidl.performTouchInput { swipeUp(durationMillis = 150) }
        assertTrue(lidl.getUnclippedBoundsInRoot().top < originalTop)
        assertEquals(original, wallet.order)
        assertFalse(wallet.state.value.showLidlQr)
    }

    @Test
    fun holdingNearBottomScrollsToTheNextCard() {
        val wallet = showWallet(height = 360.dp)
        val viewport = compose.onNodeWithTag("wallet")
        val source = card("Lidl Plus").fetchSemanticsNode().boundsInRoot.center
        val bounds = viewport.fetchSemanticsNode().boundsInRoot
        // The finger stays down across frames, so automatic idling would wait for edge scrolling.
        compose.mainClock.autoAdvance = false
        try {
            viewport.performTouchInput {
                down(source - bounds.topLeft)
                advanceEventTime(700)
                moveTo(Offset(source.x - bounds.left, height - 12f))
            }
            compose.mainClock.advanceTimeBy(800)
            viewport.performTouchInput { up() }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.runOnIdle { assertEquals(original.reversed(), wallet.order) }
    }

    @Test
    fun accessibilityMoveActionStillReorders() {
        val wallet = showWallet()
        val moveDown = card("Lidl Plus").fetchSemanticsNode().config[SemanticsActions.CustomActions].single()
        compose.runOnIdle {
            assertTrue(moveDown.action())
            assertEquals(original.reversed(), wallet.order)
        }
    }

    private fun showWallet(height: Dp = Dp.Unspecified): WalletViewModel {
        repository.saveCardNumber(CardProvider.LIDL_PLUS, "771234567890123450")
        repository.saveCardNumber(CardProvider.S_BONUS, "600407123456789011")
        val wallet = viewModel()
        compose.setContent {
            EtuilijaTheme {
                val size = Modifier.width(250.dp)
                val viewport = if (height == Dp.Unspecified) size else size.height(height)
                Box(viewport.testTag("wallet")) { WalletScreen(wallet) }
            }
        }
        return wallet
    }

    private fun card(title: String) = compose.onNode(hasText(title) and hasClickAction())

    private fun dragLidl(cancelDrag: Boolean) {
        val lidl = card("Lidl Plus")
        val source = lidl.fetchSemanticsNode().boundsInRoot
        val target = card("S-Etukortti").fetchSemanticsNode().boundsInRoot
        lidl.performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(Offset(0f, target.center.y - source.center.y + 16f))
            if (cancelDrag) cancel() else up()
        }
        compose.waitForIdle()
    }
}
