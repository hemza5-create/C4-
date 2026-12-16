package com.example.ui.screens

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.HumanLikeEngine
import com.example.data.HelperFeatureKey
import com.example.data.HelperSettings
import com.example.ui.BoardUiState
import com.example.ui.components.HelperControlPanel
import com.example.ui.theme.AggressiveAmber
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateVoid
import com.example.ui.theme.TacticalBlueLight

@Composable
fun ControlsScreen(
    settings: HelperSettings,
    boardState: BoardUiState,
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
        modifier = modifier
            .fillMaxSize()
            .background(SlateVoid),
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Engine & Calibration",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Configure Classical vs Aggressive style, Human-Like 70–85% accuracy steering, and Elo noise.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }

            // Telemetry Summary Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "ACTIVE ENGINE",
                        value = if (settings.aggressive) "Aggressive" else "Classical",
                        accent = if (settings.aggressive) AggressiveAmber else TacticalBlueLight,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "CALIBRATED ELO",
                        value = if (elo > 0) "$elo" else "Full",
                        accent = EmeraldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "NOISE / CAP",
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
                    color = SlateCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SlateOutline, RoundedCornerShape(14.dp))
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
                                text = "Lichess Cloud Eval Enrichment",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "Uses cached grandmaster-depth evaluations online when available; falls back automatically to the on-device Kotlin engine.",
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

            // Full Uncollapsed Helper Panel
            item {
                HelperControlPanel(
                    settings = settings,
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
private fun StatTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateObsidian,
        modifier = modifier.border(1.dp, SlateOutline.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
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
