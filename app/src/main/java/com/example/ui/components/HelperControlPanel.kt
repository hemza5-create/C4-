package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.chess.HumanLikeEngine
import com.example.data.HelperFeatureKey
import com.example.data.HelperSettings
import com.example.ui.theme.AggressiveAmber
import com.example.ui.theme.AggressiveContainer
import com.example.ui.theme.AppModalAlpha
import com.example.ui.theme.AppSurfaceAlpha
import com.example.ui.theme.AppSurfaceElevatedAlpha
import com.example.ui.theme.AppSurfaceSubtleAlpha
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateButton
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateVoid
import com.example.ui.theme.TacticalBlue
import com.example.ui.theme.TacticalBlueLight

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HelperControlPanel(
    settings: HelperSettings,
    isArabic: Boolean,
    headline: String,
    detail: String,
    isWarning: Boolean,
    isThinking: Boolean,
    accuracyMean: Double,
    accuracyCount: Int,
    debugLines: List<String>,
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
    onToggleQuickControls: () -> Unit,
    onToggleFeatureVisibility: (HelperFeatureKey) -> Unit,
    modifier: Modifier = Modifier,
    collapsible: Boolean = true,
    initialCollapsed: Boolean = false
) {
    var collapsed by remember { mutableStateOf(initialCollapsed) }
    var choosingButtons by remember { mutableStateOf(false) }
    var howToOpen by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, SlateOutline.copy(alpha = 0.34f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = SlateCard.copy(alpha = AppSurfaceAlpha),
        tonalElevation = 0.dp
    ) {
        Column {
            // Signature Obsidian Title Bar (mirrors the userscript's #11151C bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateObsidian.copy(alpha = AppSurfaceElevatedAlpha))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (settings.enabled) EmeraldBright else InkMuted)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.helper_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (settings.enabled) EmeraldBright else InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Gear: tap = show/hide buttons, long-press = customize visible buttons
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = {
                                if (choosingButtons) {
                                    choosingButtons = false
                                } else {
                                    onToggleQuickControls()
                                }
                            },
                            onLongClick = {
                                collapsed = false
                                choosingButtons = !choosingButtons
                            }
                        )
                        .testTag("helper_gear_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.cd_gear),
                        tint = if (choosingButtons) EmeraldAccent else InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (collapsible) {
                    IconButton(
                        onClick = { collapsed = !collapsed },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("helper_collapse_button")
                    ) {
                        Icon(
                            imageVector = if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                            contentDescription = stringResource(if (collapsed) R.string.cd_expand else R.string.cd_collapse),
                            tint = InkSecondary
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !collapsed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Status / Recommendation Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SlateVoid.copy(alpha = AppSurfaceSubtleAlpha))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = headline,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isWarning) AggressiveAmber else TacticalBlueLight,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.humanLike) {
                                val accLabel = if (accuracyCount > 0) {
                                    "${"%.0f".format(accuracyMean)}%"
                                } else "${HumanLikeEngine.ACC_LOW}-${HumanLikeEngine.ACC_HIGH}%"
                                Surface(
                                    color = EmeraldDeep,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "ACC $accLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldBright,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (detail.isNotBlank()) {
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isWarning) AggressiveAmber else InkSecondary
                            )
                        }
                        if (isThinking) {
                            Text(
                                text = stringResource(R.string.analyzing_candidates),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldAccent
                            )
                        }
                    }

                    // Debug Telemetry Block
                    AnimatedVisibility(visible = !settings.hideDebug && debugLines.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SlateObsidian.copy(alpha = AppSurfaceElevatedAlpha))
                                .border(1.dp, SlateOutline.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            debugLines.forEach { line ->
                                Text(
                                    text = line,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    color = if (line.startsWith("!")) AggressiveAmber else InkSecondary
                                )
                            }
                        }
                    }

                    // Customize Buttons Mode (triggered by long-pressing Gear)
                    if (choosingButtons) {
                        val shownWord = stringResource(R.string.state_shown)
                        val hiddenWord = stringResource(R.string.state_hidden)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.customize_buttons_prompt),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary
                            )
                            HelperFeatureKey.entries.forEach { key ->
                                val visible = settings.isFeatureVisible(key)
                                HelperTogglePill(
                                    label = "${key.displayName(isArabic)}: ${if (visible) shownWord else hiddenWord}",
                                    active = visible,
                                    onClick = { onToggleFeatureVisibility(key) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            HelperTogglePill(
                                label = stringResource(R.string.done_customizing),
                                active = false,
                                onClick = { choosingButtons = false },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (settings.showQuickControls) {
                        // 1. Helper ON / OFF
                        if (settings.isFeatureVisible(HelperFeatureKey.POWER)) {
                            HelperTogglePill(
                                label = stringResource(if (settings.enabled) R.string.helper_on else R.string.helper_off),
                                active = settings.enabled,
                                onClick = onToggleEnabled,
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.PowerSettingsNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toggle_helper_power")
                            )
                        }

                        // 2. Engine Mode: Normal vs Aggressive
                        if (settings.isFeatureVisible(HelperFeatureKey.ENGINE)) {
                            HelperTogglePill(
                                label = stringResource(
                                    if (settings.aggressive) R.string.engine_aggressive_label
                                    else R.string.engine_normal_label
                                ),
                                active = settings.aggressive,
                                activeBg = AggressiveContainer,
                                activeBorder = AggressiveAmber,
                                activeInk = AggressiveAmber,
                                onClick = onToggleAggressive,
                                leadingIcon = {
                                    Icon(
                                        if (settings.aggressive) Icons.Filled.Bolt else Icons.Filled.Shield,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toggle_engine_mode")
                            )
                        }

                        // 3. Fast Checkmate & Avoid Draws
                        val showMate = settings.isFeatureVisible(HelperFeatureKey.MATE)
                        val showDraws = settings.isFeatureVisible(HelperFeatureKey.DRAWS)
                        if (showMate || showDraws) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (showMate) {
                                    HelperTogglePill(
                                        label = stringResource(R.string.fast_mate_label),
                                        active = settings.fastMate,
                                        onClick = onToggleFastMate,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("toggle_fast_mate")
                                    )
                                }
                                if (showDraws) {
                                    HelperTogglePill(
                                        label = stringResource(R.string.avoid_draws_label),
                                        active = settings.avoidDraws,
                                        onClick = onToggleAvoidDraws,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("toggle_avoid_draws")
                                    )
                                }
                            }
                        }

                        // 4. Human-Like & Hide Debug
                        val showHuman = settings.isFeatureVisible(HelperFeatureKey.HUMAN)
                        val showDebug = settings.isFeatureVisible(HelperFeatureKey.HIDE_DEBUG)
                        if (showHuman || showDebug) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (showHuman) {
                                    HelperTogglePill(
                                        label = stringResource(R.string.human_like_label),
                                        active = settings.humanLike,
                                        onClick = onToggleHumanLike,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("toggle_human_like")
                                    )
                                }
                                if (showDebug) {
                                    HelperTogglePill(
                                        label = stringResource(
                                            if (settings.hideDebug) R.string.debug_hidden else R.string.debug_visible
                                        ),
                                        active = !settings.hideDebug,
                                        onClick = onToggleHideDebug,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("toggle_hide_debug")
                                    )
                                }
                            }
                        }

                        // 5. Type your Elo (100 - 3000) + Quick presets
                        if (settings.isFeatureVisible(HelperFeatureKey.ELO)) {
                            OutlinedTextField(
                                value = settings.eloText,
                                onValueChange = onEloChange,
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        stringResource(R.string.elo_placeholder),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted
                                    )
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                textStyle = MaterialTheme.typography.labelMedium.copy(color = InkPrimary),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = TacticalBlue,
                                    unfocusedBorderColor = SlateOutline.copy(alpha = 0.5f),
                                    focusedContainerColor = SlateObsidian.copy(alpha = AppSurfaceAlpha),
                                    unfocusedContainerColor = SlateObsidian.copy(alpha = AppSurfaceAlpha)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("elo_input")
                            )

                            val maxLabel = stringResource(R.string.elo_max)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("800", "1200", "1500", "2000", "2500", "").forEach { preset ->
                                    val isSelected = settings.eloText == preset
                                    Surface(
                                        onClick = { onEloChange(preset) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) TacticalBlue.copy(alpha = 0.72f) else SlateButton.copy(alpha = AppSurfaceElevatedAlpha)
                                    ) {
                                        Text(
                                            text = if (preset.isEmpty()) maxLabel else preset,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 6. Think time & My piece
                        val showThink = settings.isFeatureVisible(HelperFeatureKey.THINK)
                        val showSide = settings.isFeatureVisible(HelperFeatureKey.SIDE)
                        if (showThink || showSide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (showThink) {
                                    HelperTogglePill(
                                        label = stringResource(R.string.think_prefix, settings.thinkSpeed.label(isArabic)),
                                        active = false,
                                        onClick = onCycleThink,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cycle_think_speed")
                                    )
                                }
                                if (showSide) {
                                    HelperTogglePill(
                                        label = stringResource(R.string.my_piece_prefix, settings.side.label(isArabic)),
                                        active = false,
                                        onClick = onCycleSide,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cycle_my_side")
                                    )
                                }
                            }
                        }

                        // 7. Both sides
                        if (settings.isFeatureVisible(HelperFeatureKey.BOTH)) {
                            HelperTogglePill(
                                label = stringResource(
                                    if (settings.bothSides) R.string.both_sides_on else R.string.both_sides_off
                                ),
                                active = settings.bothSides,
                                onClick = onToggleBothSides,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toggle_both_sides")
                            )
                        }

                        // 8. Auto move (Practice board)
                        if (settings.isFeatureVisible(HelperFeatureKey.AUTO)) {
                            HelperTogglePill(
                                label = stringResource(
                                    if (settings.autoMovePractice) R.string.auto_move_on else R.string.auto_move_off
                                ),
                                active = settings.autoMovePractice,
                                onClick = onRequestAutoMove,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toggle_auto_move")
                            )
                        }

                        // 9. How to use
                        if (settings.isFeatureVisible(HelperFeatureKey.HOWTO)) {
                            HelperTogglePill(
                                label = stringResource(if (howToOpen) R.string.hide_guide else R.string.show_guide),
                                active = howToOpen,
                                onClick = { howToOpen = !howToOpen },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.HelpOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toggle_how_to")
                            )
                            AnimatedVisibility(visible = howToOpen) {
                                Text(
                                    text = stringResource(R.string.how_to_use_guide),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SlateObsidian.copy(alpha = AppSurfaceElevatedAlpha))
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HelperTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeBg: Color = EmeraldDeep,
    activeBorder: Color = EmeraldAccent,
    activeInk: Color = InkPrimary,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) activeBg.copy(alpha = 0.60f) else SlateButton.copy(alpha = AppSurfaceElevatedAlpha),
            contentColor = if (active) activeInk else InkPrimary
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(
                if (active) Modifier.border(1.dp, activeBorder.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                else Modifier
            )
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AutoMoveFairPlayDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard.copy(alpha = AppModalAlpha),
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = {
            Text(
                text = stringResource(R.string.fair_play_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.fair_play_notice),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep, contentColor = InkPrimary),
                modifier = Modifier.testTag("confirm_auto_move_button")
            ) {
                Text(stringResource(R.string.fair_play_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = InkSecondary)
            }
        }
    )
}
