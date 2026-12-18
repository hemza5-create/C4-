package com.example.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppLanguage
import com.example.ui.theme.AggressiveAmber
import com.example.ui.theme.AppSurfaceAlpha
import com.example.ui.theme.AppSurfaceElevatedAlpha
import com.example.ui.theme.CheckmateRed
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LegalApprovedContainer
import com.example.ui.theme.LegalApprovedGreen
import com.example.ui.theme.LegalPendingContainer
import com.example.ui.theme.LegalPendingRed
import com.example.ui.theme.LegalPendingText
import com.example.ui.theme.SlateButton
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TacticalBlue
import com.example.ui.theme.TacticalBlueLight
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private data class LegalArticleItem(
    val number: Int,
    val titleRes: Int,
    val bodyRes: Int,
    val isElectronic: Boolean
)

private val CIVIL_ARTICLES = listOf(
    LegalArticleItem(1, R.string.legal_civil_1_title, R.string.legal_civil_1_body, isElectronic = false),
    LegalArticleItem(2, R.string.legal_civil_2_title, R.string.legal_civil_2_body, isElectronic = false),
    LegalArticleItem(3, R.string.legal_civil_3_title, R.string.legal_civil_3_body, isElectronic = false),
    LegalArticleItem(4, R.string.legal_civil_4_title, R.string.legal_civil_4_body, isElectronic = false),
    LegalArticleItem(5, R.string.legal_civil_5_title, R.string.legal_civil_5_body, isElectronic = false),
    LegalArticleItem(6, R.string.legal_civil_6_title, R.string.legal_civil_6_body, isElectronic = false)
)

private val ELECTRONIC_ARTICLES = listOf(
    LegalArticleItem(7, R.string.legal_elec_7_title, R.string.legal_elec_7_body, isElectronic = true),
    LegalArticleItem(8, R.string.legal_elec_8_title, R.string.legal_elec_8_body, isElectronic = true),
    LegalArticleItem(9, R.string.legal_elec_9_title, R.string.legal_elec_9_body, isElectronic = true),
    LegalArticleItem(10, R.string.legal_elec_10_title, R.string.legal_elec_10_body, isElectronic = true),
    LegalArticleItem(11, R.string.legal_elec_11_title, R.string.legal_elec_11_body, isElectronic = true),
    LegalArticleItem(12, R.string.legal_elec_12_title, R.string.legal_elec_12_body, isElectronic = true)
)

private enum class LegalPageLanguage(
    val tag: String,
    val labelRes: Int,
    val locale: Locale,
    val isRtl: Boolean
) {
    ARABIC("legal_lang_ar", R.string.language_arabic, Locale("ar"), true),
    ENGLISH("legal_lang_en", R.string.language_english, Locale.ENGLISH, false),
    FRENCH("legal_lang_fr", R.string.language_french, Locale.FRENCH, false);

    companion object {
        fun fromAppLanguage(appLanguage: AppLanguage): LegalPageLanguage {
            val langCode = appLanguage.resolveLocale().language.lowercase(Locale.ROOT)
            return when {
                langCode.startsWith("ar") -> ARABIC
                langCode.startsWith("fr") -> FRENCH
                else -> ENGLISH
            }
        }
    }
}

private class LocalizedLegalContext(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

@Composable
fun LegalAgreementScreen(
    accepted: Boolean,
    acceptedAtMillis: Long,
    appLanguage: AppLanguage,
    onAcceptAgreement: () -> Unit,
    onRevokeAgreement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedInitial = LegalPageLanguage.fromAppLanguage(appLanguage)
    var selectedLanguage by rememberSaveable(appLanguage) { mutableStateOf(resolvedInitial) }

    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val (localizedContext, localizedConfig) = remember(baseContext, baseConfig, selectedLanguage) {
        val config = Configuration(baseConfig).apply {
            setLocale(selectedLanguage.locale)
            setLayoutDirection(selectedLanguage.locale)
        }
        val resContext = baseContext.createConfigurationContext(config)
        LocalizedLegalContext(baseContext, resContext.resources) to config
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides if (selectedLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        LegalAgreementScreenContent(
            accepted = accepted,
            acceptedAtMillis = acceptedAtMillis,
            selectedLanguage = selectedLanguage,
            onSelectLanguage = { selectedLanguage = it },
            onAcceptAgreement = onAcceptAgreement,
            onRevokeAgreement = onRevokeAgreement,
            modifier = modifier
        )
    }
}

@Composable
private fun LegalAgreementScreenContent(
    accepted: Boolean,
    acceptedAtMillis: Long,
    selectedLanguage: LegalPageLanguage,
    onSelectLanguage: (LegalPageLanguage) -> Unit,
    onAcceptAgreement: () -> Unit,
    onRevokeAgreement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalArticles = CIVIL_ARTICLES.size + ELECTRONIC_ARTICLES.size
    val listState = rememberLazyListState()
    var maxViewedArticles by remember { mutableIntStateOf(1) }

    val visibleArticleCount by remember {
        derivedStateOf {
            val lastVisibleArticleIndex = listState.layoutInfo.visibleItemsInfo
                .mapNotNull { info -> (info.key as? String)?.removePrefix("article_")?.toIntOrNull() }
                .maxOrNull() ?: 1
            lastVisibleArticleIndex.coerceIn(1, totalArticles)
        }
    }

    LaunchedEffect(visibleArticleCount) {
        if (visibleArticleCount > maxViewedArticles) {
            maxViewedArticles = visibleArticleCount
        }
    }

    val buttonContainerColor by animateColorAsState(
        targetValue = if (accepted) LegalApprovedGreen else LegalPendingRed,
        animationSpec = tween(durationMillis = 280),
        label = "legal_button_container_color"
    )
    val buttonBorderColor by animateColorAsState(
        targetValue = if (accepted) EmeraldAccent else CheckmateRed,
        animationSpec = tween(durationMillis = 280),
        label = "legal_button_border_color"
    )
    val statusContainerColor by animateColorAsState(
        targetValue = if (accepted) LegalApprovedContainer else LegalPendingContainer,
        animationSpec = tween(durationMillis = 280),
        label = "legal_status_container_color"
    )

    val formattedDate = remember(acceptedAtMillis, selectedLanguage) {
        if (acceptedAtMillis > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, selectedLanguage.locale)
                .format(Date(acceptedAtMillis))
        } else {
            ""
        }
    }

    val headerShadow = Shadow(
        color = Color.Black.copy(alpha = 0.85f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = (if (accepted) LegalApprovedGreen else LegalPendingRed).copy(alpha = 0.22f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (accepted) Icons.Filled.CheckCircle else Icons.Filled.Gavel,
                            contentDescription = stringResource(R.string.legal_title),
                            tint = if (accepted) EmeraldAccent else CheckmateRed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.legal_title),
                        style = MaterialTheme.typography.headlineSmall.copy(shadow = headerShadow),
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.legal_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(shadow = headerShadow),
                        color = InkPrimary.copy(alpha = 0.88f)
                    )
                }
            }

            // Trilingual Page Language Selector (العربية / English / Français)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateCard.copy(alpha = AppSurfaceAlpha),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SlateOutline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Translate,
                        contentDescription = stringResource(R.string.cd_switch_language),
                        tint = TacticalBlueLight,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(18.dp)
                    )
                    LegalPageLanguage.entries.forEach { lang ->
                        val isSelected = selectedLanguage == lang
                        Button(
                            onClick = { onSelectLanguage(lang) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) {
                                    TacticalBlue.copy(alpha = 0.78f)
                                } else {
                                    SlateButton.copy(alpha = AppSurfaceElevatedAlpha)
                                },
                                contentColor = InkPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(lang.tag)
                        ) {
                            Text(
                                text = stringResource(lang.labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // All Civil and Electronic Legal Articles above the bottom Legal Agreement button
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("legal_articles_list"),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "section_civil") {
                    LegalSectionBanner(
                        title = stringResource(R.string.legal_section_civil),
                        icon = Icons.Filled.Balance,
                        accentColor = AggressiveAmber
                    )
                }

                itemsIndexed(
                    items = CIVIL_ARTICLES,
                    key = { _, item -> "article_${item.number}" }
                ) { _, article ->
                    LegalArticleCard(
                        article = article,
                        accepted = accepted
                    )
                }

                item(key = "section_electronic") {
                    Spacer(modifier = Modifier.height(6.dp))
                    LegalSectionBanner(
                        title = stringResource(R.string.legal_section_electronic),
                        icon = Icons.Filled.Security,
                        accentColor = TacticalBlueLight
                    )
                }

                itemsIndexed(
                    items = ELECTRONIC_ARTICLES,
                    key = { _, item -> "article_${item.number}" }
                ) { _, article ->
                    LegalArticleCard(
                        article = article,
                        accepted = accepted
                    )
                }
            }

            // Primary Legal Agreement Action Card pinned at the bottom of the page (Red -> Green upon approval)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateCard.copy(alpha = AppSurfaceElevatedAlpha),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.2.dp,
                        color = buttonBorderColor.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Reading progress indicator across all 12 articles
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.legal_reading_progress,
                                    maxViewedArticles,
                                    totalArticles
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                            Text(
                                text = "${(maxViewedArticles * 100) / totalArticles}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (accepted) EmeraldAccent else TacticalBlueLight
                            )
                        }
                        LinearProgressIndicator(
                            progress = { maxViewedArticles.toFloat() / totalArticles.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (accepted) EmeraldAccent else TacticalBlueLight,
                            trackColor = SlateOutline.copy(alpha = 0.45f)
                        )
                    }

                    // Status strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusContainerColor.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (accepted) R.string.legal_status_approved else R.string.legal_status_pending
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (accepted) EmeraldAccent else LegalPendingText,
                                modifier = Modifier.testTag("legal_status_text")
                            )
                            AnimatedVisibility(visible = accepted && formattedDate.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.legal_status_approved_at, formattedDate),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkPrimary.copy(alpha = 0.85f)
                                )
                            }
                        }

                        if (accepted) {
                            TextButton(
                                onClick = onRevokeAgreement,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("legal_revoke_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.legal_revoke_action),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkSecondary
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (!accepted) {
                                onAcceptAgreement()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = buttonContainerColor,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .border(1.dp, buttonBorderColor, RoundedCornerShape(12.dp))
                            .testTag("legal_agreement_button")
                    ) {
                        Icon(
                            imageVector = if (accepted) Icons.Filled.CheckCircle else Icons.Filled.Gavel,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = stringResource(
                                if (accepted) R.string.legal_button_approved else R.string.legal_button_pending
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSectionBanner(
    title: String,
    icon: ImageVector,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateCard.copy(alpha = AppSurfaceElevatedAlpha),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
    }
}

@Composable
private fun LegalArticleCard(
    article: LegalArticleItem,
    accepted: Boolean
) {
    val badgeAccent = when {
        accepted -> EmeraldAccent
        article.isElectronic -> TacticalBlue
        else -> AggressiveAmber
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateCard.copy(alpha = AppSurfaceAlpha),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SlateOutline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .testTag("legal_article_${article.number}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(badgeAccent.copy(alpha = 0.22f))
                        .border(1.dp, badgeAccent.copy(alpha = 0.6f), CircleShape)
                ) {
                    Text(
                        text = article.number.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = badgeAccent
                    )
                }
                Text(
                    text = stringResource(article.titleRes),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = stringResource(article.bodyRes),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = InkPrimary.copy(alpha = 0.90f)
            )
        }
    }
}
