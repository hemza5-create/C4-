package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppLanguage
import com.example.ui.screens.LegalAgreementScreen
import com.example.ui.theme.ChessHelperTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LegalAgreementScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun localizedResources(base: Context, locale: Locale) =
        base.createConfigurationContext(Configuration(base.resources.configuration).apply {
            setLocale(locale)
        }).resources

    @Test
    fun legalAgreementButtonTransitionsOnApprovalAndArticlesAppearBelow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var accepted by mutableStateOf(false)
        var acceptedAt by mutableLongStateOf(0L)

        composeTestRule.setContent {
            ChessHelperTheme(isArabic = false) {
                LegalAgreementScreen(
                    accepted = accepted,
                    acceptedAtMillis = acceptedAt,
                    appLanguage = AppLanguage.ENGLISH,
                    onAcceptAgreement = {
                        accepted = true
                        acceptedAt = 1_766_050_000_000L
                    },
                    onRevokeAgreement = {
                        accepted = false
                        acceptedAt = 0L
                    }
                )
            }
        }

        composeTestRule.waitForIdle()

        val buttonNode = composeTestRule.onNodeWithTag("legal_agreement_button")
        val listNode = composeTestRule.onNodeWithTag("legal_articles_list")

        buttonNode.assertIsDisplayed()
        buttonNode.assertTextContains(context.getString(R.string.legal_button_pending))
        composeTestRule.onNodeWithTag("legal_status_text")
            .assertTextContains(context.getString(R.string.legal_status_pending))

        // Verify the Legal Agreement button is positioned at the bottom of the page below the articles list
        val buttonBounds = buttonNode.getUnclippedBoundsInRoot()
        val listBounds = listNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Legal Agreement button (${buttonBounds.top}) to sit at the bottom below articles list (${listBounds.bottom})",
            buttonBounds.top >= listBounds.bottom
        )

        // Verify civil section & article 1 are shown, and scrolling reveals electronic articles through article 12
        composeTestRule.onNodeWithTag("legal_article_1").assertIsDisplayed()
        listNode.performScrollToKey("article_12")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("legal_article_12").assertIsDisplayed()

        // Tap the red Legal Agreement button -> transitions immediately to approved green state
        buttonNode.performClick()
        composeTestRule.waitForIdle()

        assertTrue("Expected accepted state to become true", accepted)
        buttonNode.assertTextContains(context.getString(R.string.legal_button_approved))
        composeTestRule.onNodeWithTag("legal_status_text")
            .assertTextContains(context.getString(R.string.legal_status_approved))
        composeTestRule.onNodeWithTag("legal_revoke_button").assertIsDisplayed()
    }

    @Test
    fun legalAgreementPageSwitchesBetweenArabicEnglishAndFrench() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val arRes = localizedResources(context, Locale("ar"))
        val enRes = localizedResources(context, Locale.ENGLISH)
        val frRes = localizedResources(context, Locale.FRENCH)

        composeTestRule.setContent {
            ChessHelperTheme(isArabic = false) {
                LegalAgreementScreen(
                    accepted = false,
                    acceptedAtMillis = 0L,
                    appLanguage = AppLanguage.ENGLISH,
                    onAcceptAgreement = {},
                    onRevokeAgreement = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(enRes.getString(R.string.legal_title)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("legal_agreement_button")
            .assertTextContains(enRes.getString(R.string.legal_button_pending))

        // Switch to French
        composeTestRule.onNodeWithTag("legal_lang_fr").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(frRes.getString(R.string.legal_title)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("legal_agreement_button")
            .assertTextContains(frRes.getString(R.string.legal_button_pending))

        // Switch to Arabic
        composeTestRule.onNodeWithTag("legal_lang_ar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(arRes.getString(R.string.legal_title)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("legal_agreement_button")
            .assertTextContains(arRes.getString(R.string.legal_button_pending))
    }
}
