package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppLanguage
import com.example.ui.ChessHelperViewModel
import java.util.Locale
import com.example.ui.components.AnimatedMadarBackground
import com.example.ui.components.AutoMoveFairPlayDialog
import com.example.ui.screens.BoardScreen
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.LegalAgreementScreen
import com.example.ui.screens.WebHelperScreen
import com.example.ui.theme.AppSurfaceElevatedAlpha
import com.example.ui.theme.ChessHelperTheme
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateVoid
import com.example.ui.theme.TacticalBlueDim
import com.example.ui.theme.TacticalBlueLight

private enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    BOARD("board", R.string.nav_board, Icons.Filled.GridOn, Icons.Outlined.GridOn),
    WEB("web_helper", R.string.nav_web, Icons.Filled.Language, Icons.Outlined.Language),
    CONTROLS("controls", R.string.nav_controls, Icons.Filled.Tune, Icons.Outlined.Tune),
    LEGAL("legal", R.string.nav_legal, Icons.Filled.Gavel, Icons.Outlined.Gavel)
}

private class LocalizedActivityContext(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            ChessHelperApp()
        }
    }
}

@Composable
private fun ChessHelperApp(
    viewModel: ChessHelperViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val boardState by viewModel.boardState.collectAsStateWithLifecycle()
    val webState by viewModel.webState.collectAsStateWithLifecycle()
    val showAutoDialog by viewModel.showAutoMoveDialog.collectAsStateWithLifecycle()

    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val isArabic = settings.language.resolveIsArabic()

    val (localizedContext, localizedConfig) = remember(baseContext, baseConfig, settings.language) {
        val targetLocale = settings.language.resolveLocale()
        val config = Configuration(baseConfig).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        val resContext = baseContext.createConfigurationContext(config)
        LocalizedActivityContext(baseContext, resContext.resources) to config
    }

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.BOARD) }
    var measuredBoardBounds by remember { mutableStateOf<Rect?>(null) }

    // Return to Board screen when pressing system Back on secondary tabs
    BackHandler(enabled = currentTab != AppDestination.BOARD) {
        currentTab = AppDestination.BOARD
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        ChessHelperTheme(isArabic = isArabic) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SlateVoid)
            ) {
                AnimatedMadarBackground(
                    boardBoundsInRoot = measuredBoardBounds,
                    modifier = Modifier.fillMaxSize()
                )

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 680.dp

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = SlateObsidian.copy(alpha = AppSurfaceElevatedAlpha),
                                    contentColor = InkPrimary
                                ) {
                                    AppDestination.entries.forEach { dest ->
                                        val selected = currentTab == dest
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = dest },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(dest.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = TacticalBlueLight,
                                                selectedTextColor = TacticalBlueLight,
                                                indicatorColor = TacticalBlueDim,
                                                unselectedIconColor = InkSecondary,
                                                unselectedTextColor = InkSecondary
                                            ),
                                            modifier = Modifier.testTag("nav_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = SlateObsidian.copy(alpha = AppSurfaceElevatedAlpha),
                                    contentColor = InkPrimary
                                ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TacticalBlueLight,
                                    selectedTextColor = TacticalBlueLight,
                                    indicatorColor = TacticalBlueDim,
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppDestination.BOARD -> BoardScreen(
                            boardState = boardState,
                            settings = settings,
                            isArabic = isArabic,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onSquareTap = viewModel::onSquareTap,
                            onPromotionSelect = viewModel::onPromotionSelected,
                            onPromotionCancel = viewModel::cancelPromotion,
                            onPlaySuggested = viewModel::playSuggestedMove,
                            onUndo = viewModel::undoMove,
                            onFlip = viewModel::flipBoard,
                            onReset = viewModel::resetBoard,
                            onLoadPreset = viewModel::loadPreset,
                            onLoadFen = viewModel::loadFen,
                            onSelectBoardTheme = viewModel::setBoardTheme,
                            onTogglePlayVsCpu = viewModel::togglePlayVsComputer,
                            onToggleEnabled = viewModel::toggleEnabled,
                            onToggleAggressive = viewModel::toggleAggressive,
                            onToggleFastMate = viewModel::toggleFastMate,
                            onToggleAvoidDraws = viewModel::toggleAvoidDraws,
                            onToggleHumanLike = viewModel::toggleHumanLike,
                            onToggleHideDebug = viewModel::toggleHideDebug,
                            onEloChange = viewModel::setEloText,
                            onCycleThink = viewModel::cycleThinkSpeed,
                            onCycleSide = viewModel::cycleSide,
                            onToggleBothSides = viewModel::toggleBothSides,
                            onRequestAutoMove = viewModel::requestAutoMoveToggle,
                            onToggleQuickControls = viewModel::toggleQuickControls,
                            onToggleFeatureVisibility = viewModel::toggleFeatureVisibility,
                            onBoardBoundsChanged = { bounds ->
                                val prev = measuredBoardBounds
                                if (prev == null ||
                                    abs(prev.left - bounds.left) > 0.5f ||
                                    abs(prev.top - bounds.top) > 0.5f ||
                                    abs(prev.width - bounds.width) > 0.5f
                                ) {
                                    measuredBoardBounds = bounds
                                }
                            }
                        )

                        AppDestination.WEB -> WebHelperScreen(
                            webState = webState,
                            settings = settings,
                            isArabic = isArabic,
                            onUrlChanged = viewModel::updateWebUrl,
                            onBoardPayload = viewModel::onWebBoardPayload,
                            onBoardLost = viewModel::onWebBoardLost,
                            onToggleEnabled = viewModel::toggleEnabled,
                            onToggleAggressive = viewModel::toggleAggressive,
                            onToggleFastMate = viewModel::toggleFastMate,
                            onToggleAvoidDraws = viewModel::toggleAvoidDraws,
                            onToggleHumanLike = viewModel::toggleHumanLike,
                            onToggleHideDebug = viewModel::toggleHideDebug,
                            onEloChange = viewModel::setEloText,
                            onCycleThink = viewModel::cycleThinkSpeed,
                            onCycleSide = viewModel::cycleSide,
                            onToggleBothSides = viewModel::toggleBothSides,
                            onRequestAutoMove = viewModel::requestAutoMoveToggle,
                            onToggleQuickControls = viewModel::toggleQuickControls,
                            onToggleFeatureVisibility = viewModel::toggleFeatureVisibility
                        )

                        AppDestination.CONTROLS -> ControlsScreen(
                            settings = settings,
                            boardState = boardState,
                            isArabic = isArabic,
                            onSelectLanguage = viewModel::setLanguage,
                            onSelectBoardTheme = viewModel::setBoardTheme,
                            onToggleEnabled = viewModel::toggleEnabled,
                            onToggleAggressive = viewModel::toggleAggressive,
                            onToggleFastMate = viewModel::toggleFastMate,
                            onToggleAvoidDraws = viewModel::toggleAvoidDraws,
                            onToggleHumanLike = viewModel::toggleHumanLike,
                            onToggleHideDebug = viewModel::toggleHideDebug,
                            onEloChange = viewModel::setEloText,
                            onCycleThink = viewModel::cycleThinkSpeed,
                            onCycleSide = viewModel::cycleSide,
                            onToggleBothSides = viewModel::toggleBothSides,
                            onRequestAutoMove = viewModel::requestAutoMoveToggle,
                            onToggleCloudEval = viewModel::toggleCloudEval,
                            onToggleQuickControls = viewModel::toggleQuickControls,
                            onToggleFeatureVisibility = viewModel::toggleFeatureVisibility
                        )

                        AppDestination.LEGAL -> LegalAgreementScreen(
                            accepted = settings.legalAgreementAccepted,
                            acceptedAtMillis = settings.legalAgreementAcceptedAt,
                            appLanguage = settings.language,
                            onAcceptAgreement = viewModel::acceptLegalAgreement,
                            onRevokeAgreement = viewModel::revokeLegalAgreement
                        )
                    }
                }
            }
        }
                }
            }

            if (showAutoDialog) {
                AutoMoveFairPlayDialog(
                    onConfirm = viewModel::confirmAutoMoveEnable,
                    onDismiss = viewModel::dismissAutoMoveDialog
                )
            }
        }
    }
}
