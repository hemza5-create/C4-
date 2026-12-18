package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.chess.BoardTheme
import com.example.chess.HumanLikeEngine
import com.example.data.AppLanguage
import com.example.data.HelperFeatureKey
import com.example.data.HelperSettings
import com.example.ui.BoardUiState
import com.example.ui.components.BoardThemeCarousel
import com.example.ui.components.HelperControlPanel
import com.example.ui.theme.AggressiveAmber
import com.example.ui.theme.AppSurfaceAlpha
import com.example.ui.theme.AppSurfaceElevatedAlpha
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SlateButton
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateVoid
import com.example.ui.theme.TacticalBlue
import com.example.ui.theme.TacticalBlueLight

@Composable
fun ControlsScreen(
    settings: HelperSettings,
    boardState: BoardUiState,
    isArabic: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectBoardTheme: (BoardTheme) -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleAggressive: () -> Unit,
    onToggleFastMate: () -> Unit,
    onToggleAvoidDraws: () -> Unit,
    onToggleHumanLike: () -> Unit,
    onToggleHideDebug: () -> Unit,
    onEloChange: (String) -> Unit,
    onCycleThink: () -> Unit,
    onCycleSide: () -> Unit,
    onToggleBothSides: () -> Unit,
    onRequestAutoMove: () -> Unit,
    onToggleCloudEval: () -> Unit,
    onToggleQuickControls: () -> Unit,
    onToggleFeatureVisibility: (HelperFeatureKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val elo = settings.eloNumber()
    val effectiveElo = if (elo <= 0) HumanLikeEngine.DEFAULT_ELO else elo
    val sigma = HumanLikeEngine.sigmaOf(if (elo <= 0) HumanLikeEngine.ELO_FULL else elo)
    val lossCap = HumanLikeEngine.lossCap(effectiveElo)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val headerShadow = Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 6f
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.controls_title),
                        style = MaterialTheme.typography.headlineSmall.copy(shadow = headerShadow),
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.controls_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(shadow = headerShadow),
                        color = InkPrimary.copy(alpha = 0.88f)
                    )
                }
            }

            // Bilingual Language Switcher Card (System / العربية / English)
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateCard.copy(alpha = AppSurfaceAlpha),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SlateOutline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = stringResource(R.string.cd_switch_language),
                                tint = TacticalBlueLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.language_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                        }

                        val optionRows = listOf(
                            listOf(
                                Triple(AppLanguage.SYSTEM, R.string.language_system, "lang_system"),
                                Triple(AppLanguage.ARABIC, R.string.language_arabic, "lang_ar")
                            ),
                            listOf(
                                Triple(AppLanguage.ENGLISH, R.string.language_english, "lang_en"),
                                Triple(AppLanguage.FRENCH, R.string.language_french, "lang_fr")
                            )
                        )
                        optionRows.forEach { rowOptions ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowOptions.forEach { (lang, labelRes, tag) ->
                                    val selected = settings.language == lang
                                    Button(
                                        onClick = { onSelectLanguage(lang) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (selected) TacticalBlue.copy(alpha = 0.72f) else SlateButton.copy(alpha = AppSurfaceElevatedAlpha),
                                            contentColor = InkPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag(tag)
                                    ) {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Board Appearance Color Palettes Card
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateCard.copy(alpha = AppSurfaceAlpha),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SlateOutline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = stringResource(R.string.cd_switch_board_theme),
                                tint = TacticalBlueLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.board_appearance_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Text(
                                    text = stringResource(R.string.board_appearance_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }

                        BoardThemeCarousel(
                            selectedTheme = settings.boardTheme,
                            isArabic = isArabic,
                            onSelectTheme = onSelectBoardTheme
                        )
                    }
                }
            }

            // Telemetry Summary Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = stringResource(R.string.stat_active_engine),
                        value = stringResource(
                            if (settings.aggressive) R.string.engine_short_aggressive
                            else R.string.engine_short_classical
                        ),
                        accent = if (settings.aggressive) AggressiveAmber else TacticalBlueLight,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.stat_calibrated_elo),
                        value = if (elo > 0) "$elo" else stringResource(R.string.elo_full),
                        accent = EmeraldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.stat_noise_cap),
                        value = "${"%.0f".format(sigma)}cp / ${"%.0f".format(lossCap)}%",
                        accent = InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Lichess Cloud Eval Enrichment Toggle
            item {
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
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.cloud_eval_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = stringResource(R.string.cloud_eval_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Switch(
                            checked = settings.useCloudEval,
                            onCheckedChange = { onToggleCloudEval() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = InkPrimary,
                                checkedTrackColor = EmeraldDeep,
                                checkedBorderColor = EmeraldAccent
                            ),
                            modifier = Modifier.testTag("switch_cloud_eval")
                        )
                    }
                }
            }

            // Continuous Background Motion & System Battery Restrictions Card
            item {
                BatteryOptimizationCard()
            }

            // Full Uncollapsed Helper Panel
            item {
                HelperControlPanel(
                    settings = settings,
                    isArabic = isArabic,
                    headline = boardState.statusHeadline,
                    detail = boardState.statusDetail,
                    isWarning = false,
                    isThinking = boardState.isThinking,
                    accuracyMean = boardState.accuracyMean,
                    accuracyCount = boardState.accuracyCount,
                    debugLines = boardState.debugLines,
                    onToggleEnabled = onToggleEnabled,
                    onToggleAggressive = onToggleAggressive,
                    onToggleFastMate = onToggleFastMate,
                    onToggleAvoidDraws = onToggleAvoidDraws,
                    onToggleHumanLike = onToggleHumanLike,
                    onToggleHideDebug = onToggleHideDebug,
                    onEloChange = onEloChange,
                    onCycleThink = onCycleThink,
                    onCycleSide = onCycleSide,
                    onToggleBothSides = onToggleBothSides,
                    onRequestAutoMove = onRequestAutoMove,
                    onToggleQuickControls = onToggleQuickControls,
                    onToggleFeatureVisibility = onToggleFeatureVisibility,
                    collapsible = false,
                    initialCollapsed = false
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun BatteryOptimizationCard() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkIgnoringBattery(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }
    }

    var isUnrestricted by remember { mutableStateOf(checkIgnoringBattery()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isUnrestricted = checkIgnoringBattery()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.BatteryChargingFull,
                contentDescription = null,
                tint = if (isUnrestricted) EmeraldAccent else TacticalBlueLight,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.battery_unrestricted_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Text(
                    text = stringResource(
                        if (isUnrestricted) R.string.battery_unrestricted_active
                        else R.string.battery_unrestricted_restricted
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            if (!isUnrestricted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Button(
                    onClick = {
                        val optIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(optIntent) }
                            .onFailure { runCatching { context.startActivity(appDetails) } }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalBlue.copy(alpha = 0.72f),
                        contentColor = InkPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("battery_exemption_button")
                ) {
                    Text(
                        text = stringResource(R.string.battery_open_settings),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateObsidian.copy(alpha = AppSurfaceAlpha),
        modifier = modifier.border(1.dp, SlateOutline.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}
