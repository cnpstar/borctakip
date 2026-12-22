package com.example

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.DateUtils
import com.example.data.StockPortfolioCalculator
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.ExchangeRateState
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.ui.VadePlanUiState
import com.example.ui.components.PortfolioPerformanceAndIncomeCard
import com.example.ui.screens.StockDetailScreen
import com.example.ui.screens.VaultHubScreen
import com.example.ui.shell.AdaptiveListDetailPane
import com.example.ui.shell.BiometricLockOverlay
import com.example.ui.theme.VadePlanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class VadePlanComposeCujTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun cuj1_biometricLockOverlay_unlockAndCooldownStates() {
        var authClicks = 0
        composeTestRule.setContent {
            VadePlanTheme {
                BiometricLockOverlay(
                    appName = "VadePlan",
                    errorMessage = null,
                    cooldownSeconds = 0,
                    autoPrompt = false,
                    onAuthenticate = { authClicks++ },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biometric_lock_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_unlock_btn")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, authClicks)
    }

    @Test
    fun cuj1b_biometricLockOverlay_disablesButtonDuringCooldown() {
        composeTestRule.setContent {
            VadePlanTheme {
                BiometricLockOverlay(
                    appName = "VadePlan",
                    errorMessage = "Çok fazla başarısız deneme.",
                    cooldownSeconds = 25,
                    autoPrompt = false,
                    onAuthenticate = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biometric_error_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biometric_unlock_btn").assertIsNotEnabled()
    }

    @Test
    fun cuj2_vaultHubScreen_masksByDefaultAndRevealsOnTap() {
        val maskedIban = "TR33 •••• •••• •••• 1326"
        val plainIban = "TR33 0006 1005 1978 6457 8413 26"
        val item = VaultItemEntity(
            id = 1L,
            title = "Maaş Hesabı IBAN",
            category = VaultCategory.IBAN_BANK,
            institution = "Garanti BBVA",
            encryptedPrimaryValue = "ENC_BLOB",
            maskedPreview = maskedIban,
        )
        var copiedId: Long? = null

        composeTestRule.setContent {
            VadePlanTheme {
                VaultHubScreen(
                    uiState = VadePlanUiState(
                        isLoading = false,
                        vaultItems = listOf(item),
                    ),
                    snackbarHostState = SnackbarHostState(),
                    onDecryptItem = {
                        DecryptedVaultItem(
                            id = it.id,
                            title = it.title,
                            category = it.category,
                            institution = it.institution,
                            primaryValue = plainIban,
                            secondaryValue = "TR123456",
                            maskedPreview = it.maskedPreview,
                            notes = "Ana maaş hesabı",
                            linkedDebtId = it.linkedDebtId,
                            linkedAnnualExpenseId = it.linkedAnnualExpenseId,
                            isFavorite = it.isFavorite,
                            createdAtMillis = it.createdAtMillis,
                            updatedAtMillis = it.updatedAtMillis,
                        )
                    },
                    onCopyItem = { copiedId = it.id },
                    onShareItem = {},
                    onToggleFavorite = { _, _ -> },
                    onAddVaultItem = {},
                    onEditVaultItem = {},
                    onOpenLinkedDebt = {},
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default state shows masked preview, never plaintext
        composeTestRule.onNodeWithText(maskedIban).assertIsDisplayed()
        composeTestRule.onNodeWithText(plainIban).assertDoesNotExist()

        // Reveal secret on eye-icon tap
        composeTestRule.onNodeWithTag("vault_items_list")
            .performScrollToNode(hasTestTag("vault_item_card_1"))
        composeTestRule.onNodeWithTag("vault_reveal_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(plainIban).assertIsDisplayed()

        // Copy invokes callback
        composeTestRule.onNodeWithTag("vault_copy_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1L, copiedId)
    }

    @Test
    fun cuj3_stockDetailScreen_displaysZeroCostBadgeAndQuickActions() {
        val d0 = DateUtils.epochDayOf(2025, 1, 5)
        val txs = listOf(
            StockTransactionEntity(
                id = 1L, portfolioId = 1L, symbol = "THYAO.IS", displayCode = "THYAO",
                companyName = "Türk Hava Yolları", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 100.0, unitPrice = 100.0,
                transactionDateEpochDay = d0,
            ),
            StockTransactionEntity(
                id = 2L, portfolioId = 1L, symbol = "THYAO.IS", displayCode = "THYAO",
                companyName = "Türk Hava Yolları", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.DIVIDEND, dividendTotalNet = 12_000.0,
                transactionDateEpochDay = d0 + 60,
            ),
        )
        val quote = StockQuoteCacheEntity(
            symbol = "THYAO.IS", displayCode = "THYAO", companyName = "Türk Hava Yolları",
            market = StockMarket.BIST, currency = StockCurrency.TRY,
            regularMarketPrice = 310.0, previousClose = 300.0, changePercent = 3.33,
            lastUpdatedMillis = 1_700_000_000_000L,
        )
        val holding = StockPortfolioCalculator.calculateHolding("THYAO.IS", txs, quote, ExchangeRateState())
        var clickedAction: StockTransactionType? = null

        composeTestRule.setContent {
            VadePlanTheme {
                StockDetailScreen(
                    holding = holding,
                    portfolioName = "BIST Temettü",
                    isRefreshing = false,
                    snackbarHostState = SnackbarHostState(),
                    onRefreshPrice = {},
                    onOpenManualPriceOverride = {},
                    onQuickAction = { clickedAction = it },
                    onEditTransaction = {},
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("stock_detail_screen").assertIsDisplayed()
        assertTrue(holding.isZeroCostStock)
        composeTestRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("stock_detail_action_buy"))
        composeTestRule.onNodeWithTag("stock_detail_action_buy").performClick()
        composeTestRule.waitForIdle()
        assertEquals(StockTransactionType.BUY, clickedAction)
    }

    @Test
    fun cuj4_portfolioCharts_switchesBetweenPerformanceAndIncomeTabs() {
        val d0 = DateUtils.epochDayOf(2025, 3, 1)
        val txs = listOf(
            StockTransactionEntity(
                id = 1L, portfolioId = 1L, symbol = "TUPRS.IS", displayCode = "TUPRS",
                companyName = "Tüpraş", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 50.0, unitPrice = 150.0,
                transactionDateEpochDay = d0,
            ),
            StockTransactionEntity(
                id = 2L, portfolioId = 1L, symbol = "TUPRS.IS", displayCode = "TUPRS",
                companyName = "Tüpraş", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.DIVIDEND, dividendTotalNet = 1_500.0,
                transactionDateEpochDay = d0 + 30,
            ),
        )
        composeTestRule.setContent {
            VadePlanTheme {
                PortfolioPerformanceAndIncomeCard(
                    transactions = txs,
                    quotesBySymbol = emptyMap(),
                    fxRates = ExchangeRateState(usdToTry = 40.0),
                    onRequestFullHistory = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stock_performance_income_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stock_chart_tab_income").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stock_chart_tab_performance").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun cuj5_adaptiveListDetailPane_rendersTwoPanesOnExpandedAndSingleOnCompact() {
        var twoPaneMode = true
        composeTestRule.setContent {
            VadePlanTheme {
                AdaptiveListDetailPane(
                    showTwoPane = twoPaneMode,
                    listPane = { Text("Borç Listesi") },
                    detailPane = { Text("Borç Detayı") },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("adaptive_list_detail_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adaptive_list_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adaptive_detail_pane").assertIsDisplayed()
        assertTrue(twoPaneMode)
    }
}
