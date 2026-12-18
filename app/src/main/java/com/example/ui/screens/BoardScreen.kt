package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chess.BoardTheme
import com.example.chess.ChessCore
import com.example.chess.MoveKind
import com.example.chess.PresetPosition
import com.example.chess.PresetPositions
import com.example.data.HelperFeatureKey
import com.example.data.HelperSettings
import com.example.ui.BoardUiState
import com.example.ui.components.BoardAppearanceSheetContent
import com.example.ui.components.ChessPieceCanvas
import com.example.ui.components.EvaluationBar
import com.example.ui.components.HelperControlPanel
import com.example.ui.components.InteractiveChessBoard
import com.example.ui.theme.AggressiveAmber
import com.example.ui.theme.AggressiveContainer
import com.example.ui.theme.AppModalAlpha
import com.example.ui.theme.AppSurfaceAlpha
import com.example.ui.theme.AppSurfaceElevatedAlpha
import com.example.ui.theme.AppSurfaceSubtleAlpha
import com.example.ui.theme.CheckmateContainer
import com.example.ui.theme.CheckmateRed
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SlateButton
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateVoid
import com.example.ui.theme.TacticalBlue
import com.example.ui.theme.TacticalBlueDim
import com.example.ui.theme.TacticalBlueLight
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    boardState: BoardUiState,
    settings: HelperSettings,
    isArabic: Boolean,
    onToggleLanguage: () -> Unit,
    onSquareTap: (Int) -> Unit,
    onPromotionSelect: (Char) -> Unit,
    onPromotionCancel: () -> Unit,
    onPlaySuggested: () -> Unit,
    onUndo: () -> Unit,
    onFlip: () -> Unit,
    onReset: () -> Unit,
    onLoadPreset: (PresetPosition) -> Unit,
    onLoadFen: (String) -> Boolean,
    onSelectBoardTheme: (BoardTheme) -> Unit,
    onTogglePlayVsCpu: () -> Unit,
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
    onBoardBoundsChanged: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showPresetsSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Tactical Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val headerShadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 6f
                        )
                        Text(
                            text = stringResource(R.string.board_title),
                            style = MaterialTheme.typography.headlineSmall.copy(shadow = headerShadow),
                            color = InkPrimary
                        )
                        val modeSubtitle = buildString {
                            append(
                                if (settings.aggressive) {
                                    if (isArabic) "هجومي" else "Aggressive"
                                } else {
                                    if (isArabic) "كلاسيكي" else "Normal"
                                }
                            )
                            if (settings.humanLike) append(if (isArabic) " • بشري" else " • Human-Like")
                            val elo = settings.eloNumber()
                            if (elo > 0) append(" • Elo $elo")
                            val sideWord = ChessCore.sideName(boardState.position.turn, isArabic)
                            append(if (isArabic) " • دور $sideWord" else " • $sideWord to move")
                        }
                        Text(
                            text = modeSubtitle,
                            style = MaterialTheme.typography.bodySmall.copy(shadow = headerShadow),
                            color = InkPrimary.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleLanguage,
                            shape = RoundedCornerShape(10.dp),
                            color = SlateButton.copy(alpha = AppSurfaceElevatedAlpha),
                            modifier = Modifier.testTag("toggle_language_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Translate,
                                    contentDescription = stringResource(R.string.cd_switch_language),
                                    tint = TacticalBlueLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isArabic) "EN" else "عربي",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary
                                )
                            }
                        }

                        Surface(
                            onClick = onTogglePlayVsCpu,
                            shape = RoundedCornerShape(10.dp),
                            color = if (settings.playVsComputer) {
                                EmeraldDeep.copy(alpha = 0.52f)
                            } else {
                                SlateButton.copy(alpha = AppSurfaceElevatedAlpha)
                            },
                            modifier = Modifier.testTag("toggle_vs_cpu_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.SmartToy,
                                    contentDescription = stringResource(R.string.cd_play_vs_cpu),
                                    tint = if (settings.playVsComputer) EmeraldAccent else InkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (settings.playVsComputer) R.string.mode_vs_cpu else R.string.mode_free
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = { showAppearanceSheet = true },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = SlateButton.copy(alpha = AppSurfaceElevatedAlpha),
                                contentColor = InkPrimary
                            ),
                            modifier = Modifier.testTag("cycle_board_theme_button")
                        ) {
                            Icon(
                                Icons.Filled.Palette,
                                contentDescription = stringResource(R.string.cd_switch_board_theme)
                            )
                        }
                    }
                }
            }

            // Evaluation Bar
            item {
                EvaluationBar(
                    whiteCp = boardState.evalWhiteCp,
                    whiteMate = boardState.evalWhiteMate
                )
            }

            // Interactive 8x8 Board with Blue Boxes + Arrow Overlay
            item {
                InteractiveChessBoard(
                    position = boardState.position,
                    flipped = boardState.flipped,
                    boardTheme = settings.boardTheme,
                    selectedSquare = boardState.selectedSquare,
                    legalDestinations = boardState.legalDestinations,
                    lastMove = boardState.lastMove,
                    suggestedMove = if (settings.enabled) boardState.suggestedMove else null,
                    onSquareTap = onSquareTap,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        val bounds = coords.boundsInRoot()
                        if (bounds.width > 0f) {
                            onBoardBoundsChanged(bounds)
                        }
                    }
                )
            }

            // Primary Action & Recommendation Banner
            item {
                RecommendationBanner(
                    state = boardState,
                    onPlaySuggested = onPlaySuggested
                )
            }

            // Board Toolbar: Undo, Flip, Reset, Puzzles / FEN
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolbarChipButton(
                        icon = { Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(18.dp)) },
                        label = stringResource(R.string.action_undo),
                        enabled = boardState.history.isNotEmpty(),
                        onClick = onUndo,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("board_undo_button")
                    )
                    ToolbarChipButton(
                        icon = { Icon(Icons.Filled.SwapVert, null, Modifier.size(18.dp)) },
                        label = stringResource(R.string.action_flip),
                        onClick = onFlip,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("board_flip_button")
                    )
                    ToolbarChipButton(
                        icon = { Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp)) },
                        label = stringResource(R.string.action_reset),
                        onClick = onReset,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("board_reset_button")
                    )
                    ToolbarChipButton(
                        icon = { Icon(Icons.Filled.Extension, null, Modifier.size(18.dp)) },
                        label = stringResource(R.string.action_puzzles),
                        onClick = { showPresetsSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("board_presets_button")
                    )
                }
            }

            // Top MultiPV Candidate Lines
            val cands = boardState.suggestion?.candidates.orEmpty().take(3)
            if (cands.isNotEmpty() && settings.enabled) {
                item {
                    CandidateLinesCard(
                        candidates = cands,
                        chosenMove = boardState.suggestion?.move
                    )
                }
            }

            // Move History Ribbon
            if (boardState.history.isNotEmpty()) {
                item {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(boardState.history) { entry ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SlateCard.copy(alpha = AppSurfaceAlpha),
                                    modifier = Modifier.border(
                                        1.dp,
                                        SlateOutline.copy(alpha = 0.42f),
                                        RoundedCornerShape(8.dp)
                                    )
                                ) {
                                    val prefix =
                                        if (entry.isWhite) "${entry.moveNumber}. " else "${entry.moveNumber}... "
                                    Text(
                                        text = "$prefix${entry.san}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Helper Control Panel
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
                    collapsible = true,
                    initialCollapsed = false
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    // Promotion Picker Dialog
    if (boardState.pendingPromotion != null) {
        val isWhite = boardState.position.turn == 'w'
        AlertDialog(
            onDismissRequest = onPromotionCancel,
            containerColor = SlateCard.copy(alpha = AppModalAlpha),
            title = { Text(stringResource(R.string.promote_title), color = InkPrimary) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf('q', 'r', 'b', 'n').forEach { p ->
                        val pieceChar = if (isWhite) p.uppercaseChar() else p
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SlateButton.copy(alpha = AppSurfaceElevatedAlpha))
                                .clickable { onPromotionSelect(p) }
                                .testTag("promote_$p"),
                            contentAlignment = Alignment.Center
                        ) {
                            ChessPieceCanvas(piece = pieceChar, modifier = Modifier.size(48.dp))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onPromotionCancel) {
                    Text(stringResource(R.string.action_cancel), color = InkSecondary)
                }
            }
        )
    }

    // Presets & FEN Loader Bottom Sheet
    if (showPresetsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPresetsSheet = false },
            containerColor = SlateCard.copy(alpha = AppModalAlpha)
        ) {
            PresetsAndFenSheet(
                currentFen = boardState.position.toFen(),
                isArabic = isArabic,
                onSelectPreset = {
                    onLoadPreset(it)
                    showPresetsSheet = false
                },
                onApplyFen = { fen ->
                    val ok = onLoadFen(fen)
                    if (ok) showPresetsSheet = false
                    ok
                }
            )
        }
    }

    // Board Appearance & Color Palette Bottom Sheet
    if (showAppearanceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            containerColor = SlateCard.copy(alpha = AppModalAlpha)
        ) {
            BoardAppearanceSheetContent(
                selectedTheme = settings.boardTheme,
                isArabic = isArabic,
                onSelectTheme = { theme ->
                    onSelectBoardTheme(theme)
                    showAppearanceSheet = false
                }
            )
        }
    }
}

@Composable
private fun RecommendationBanner(
    state: BoardUiState,
    onPlaySuggested: () -> Unit
) {
    val kind = state.suggestion?.kind
    val (badgeText, badgeBg, badgeInk) = when (kind) {
        MoveKind.MATE -> Triple(stringResource(R.string.badge_fast_mate), CheckmateContainer, CheckmateRed)
        MoveKind.ATTACK -> Triple(stringResource(R.string.badge_aggressive), AggressiveContainer, AggressiveAmber)
        MoveKind.HUMAN -> Triple(stringResource(R.string.badge_human_like), EmeraldDeep, EmeraldAccent)
        MoveKind.BEST -> Triple(stringResource(R.string.badge_best_move), TacticalBlueDim, TacticalBlueLight)
        null -> Triple(stringResource(R.string.badge_standby), SlateButton, InkSecondary)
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
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeInk,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (state.isThinking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = TacticalBlueLight
                        )
                    }
                }
                Text(
                    text = state.statusHeadline,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                if (state.statusDetail.isNotBlank()) {
                    Text(
                        text = state.statusDetail.lineSequence().firstOrNull().orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (state.suggestedMove != null && !state.isThinking) {
                Button(
                    onClick = onPlaySuggested,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalBlue,
                        contentColor = InkPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("play_suggested_move_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_play), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CandidateLinesCard(
    candidates: List<com.example.chess.HumanLikeEngine.EngineCandidate>,
    chosenMove: String?
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateObsidian.copy(alpha = AppSurfaceAlpha),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SlateOutline.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.multipv_header),
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    candidates.forEachIndexed { index, cand ->
                        val isChosen = cand.move == chosenMove
                        val scoreLabel = when {
                            cand.mate != null -> "${if (cand.mate > 0) "+" else "-"}M${abs(cand.mate)}"
                            cand.cp != null -> {
                                val v = cand.cp / 100.0
                                "${if (v >= 0) "+" else ""}${"%.2f".format(v)}"
                            }
                            else -> "0.00"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isChosen) TacticalBlueDim.copy(alpha = 0.48f)
                                    else SlateCard.copy(alpha = AppSurfaceSubtleAlpha)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                            Text(
                                text = scoreLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isChosen) TacticalBlueLight else EmeraldAccent
                            )
                            Text(
                                text = cand.pv.take(5).joinToString(" "),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarChipButton(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SlateButton.copy(alpha = AppSurfaceElevatedAlpha),
            contentColor = InkPrimary,
            disabledContainerColor = SlateObsidian.copy(alpha = AppSurfaceSubtleAlpha),
            disabledContentColor = InkMuted
        ),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        modifier = modifier
    ) {
        icon()
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PresetsAndFenSheet(
    currentFen: String,
    isArabic: Boolean,
    onSelectPreset: (PresetPosition) -> Unit,
    onApplyFen: (String) -> Boolean
) {
    var fenInput by remember { mutableStateOf(currentFen) }
    var fenError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.presets_title),
            style = MaterialTheme.typography.titleLarge,
            color = InkPrimary
        )

        PresetPositions.ALL.forEach { preset ->
            Surface(
                onClick = { onSelectPreset(preset) },
                shape = RoundedCornerShape(12.dp),
                color = SlateObsidian.copy(alpha = AppSurfaceAlpha),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SlateOutline.copy(alpha = 0.36f), RoundedCornerShape(12.dp))
                    .testTag("preset_${preset.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.title(isArabic), style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        Text(preset.subtitle(isArabic), style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = TacticalBlueLight)
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.load_custom_fen), style = MaterialTheme.typography.titleSmall, color = InkPrimary)
        OutlinedTextField(
            value = fenInput,
            onValueChange = {
                fenInput = it
                fenError = false
            },
            isError = fenError,
            singleLine = true,
            supportingText = if (fenError) {
                { Text(stringResource(R.string.invalid_fen_error), color = CheckmateRed) }
            } else null,
            textStyle = MaterialTheme.typography.labelSmall.copy(color = InkPrimary),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TacticalBlue,
                unfocusedBorderColor = SlateOutline.copy(alpha = 0.45f),
                focusedContainerColor = SlateObsidian.copy(alpha = AppSurfaceAlpha),
                unfocusedContainerColor = SlateObsidian.copy(alpha = AppSurfaceAlpha)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fen_input")
        )
        Button(
            onClick = { fenError = !onApplyFen(fenInput) },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TacticalBlue.copy(alpha = 0.72f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("load_fen_button")
        ) {
            Text(stringResource(R.string.apply_fen_button))
        }
        Spacer(Modifier.height(16.dp))
    }
}
