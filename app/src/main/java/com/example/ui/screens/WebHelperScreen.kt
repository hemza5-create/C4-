package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.HelperFeatureKey
import com.example.data.HelperSettings
import com.example.ui.WebHelperUiState
import com.example.ui.components.HelperControlPanel
import com.example.ui.theme.AggressiveAmber
import com.example.ui.theme.AppSurfaceAlpha
import com.example.ui.theme.AppSurfaceElevatedAlpha
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SlateButton
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateVoid
import com.example.ui.theme.TacticalBlue
import com.example.web.WebBoardBridgeScript

private data class QuickSite(val id: String, val labelRes: Int, val url: String)

private val QUICK_SITES = listOf(
    QuickSite("lichess_puzzles", R.string.site_lichess_puzzles, "https://lichess.org/training"),
    QuickSite("lichess_analysis", R.string.site_lichess_analysis, "https://lichess.org/analysis"),
    QuickSite("chesscom_analysis", R.string.site_chesscom_analysis, "https://www.chess.com/analysis"),
    QuickSite("lichess_cpu", R.string.site_lichess_cpu, "https://lichess.org/?user=computer#ai")
)

private class AndroidChessJsBridge(
    private val onBoardObservedCb: (String) -> Unit,
    private val onBoardLostCb: () -> Unit
) {
    @JavascriptInterface
    fun onBoardObserved(json: String) {
        onBoardObservedCb(json)
    }

    @JavascriptInterface
    fun onBoardLost() {
        onBoardLostCb()
    }
}

private fun cleanupWebView(wv: WebView) {
    try {
        wv.stopLoading()
        wv.webChromeClient = null
        wv.webViewClient = WebViewClient()
        wv.removeJavascriptInterface("AndroidChessHelper")
        wv.loadUrl("about:blank")
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.destroy()
    } catch (_: Exception) {
        // Safe teardown if renderer already exited
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebHelperScreen(
    webState: WebHelperUiState,
    settings: HelperSettings,
    isArabic: Boolean,
    onUrlChanged: (String, String?) -> Unit,
    onBoardPayload: (String) -> Unit,
    onBoardLost: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    var urlInput by remember { mutableStateOf(webState.currentUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var webViewInstanceKey by remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        urlInput = normalized
        onUrlChanged(normalized, null)
        if (rendererCrashed) {
            rendererCrashed = false
            webViewInstanceKey++
        } else {
            webViewRef?.loadUrl(normalized)
        }
        focusManager.clearFocus()
    }

    fun recoverWebView() {
        rendererCrashed = false
        webViewRef = null
        webViewInstanceKey++
    }

    // Push blue highlight boxes + arrow to the live WebView whenever suggestion changes
    LaunchedEffect(webState.overlayVersion, webState.suggestedMove, settings.enabled, rendererCrashed) {
        if (rendererCrashed) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        try {
            val mv = webState.suggestedMove
            if (settings.enabled && mv != null) {
                wv.evaluateJavascript(
                    "window.__chessHelperShowMove && window.__chessHelperShowMove(${mv.from}, ${mv.to});",
                    null
                )
            } else {
                wv.evaluateJavascript(
                    "window.__chessHelperClearOverlay && window.__chessHelperClearOverlay();",
                    null
                )
            }
        } catch (_: Exception) {
            // Ignore if WebView is being torn down
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Browser URL Bar + Navigation Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SlateObsidian.copy(alpha = AppSurfaceElevatedAlpha))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { webViewRef?.takeIf { !rendererCrashed && it.canGoBack() }?.goBack() },
                    modifier = Modifier.testTag("web_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = InkPrimary
                    )
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Language,
                            contentDescription = null,
                            tint = if (webState.boardDetected) EmeraldAccent else InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    placeholder = { Text(stringResource(R.string.web_url_placeholder), color = InkMuted) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(onGo = { navigateTo(urlInput) }),
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = InkPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TacticalBlue,
                        unfocusedBorderColor = SlateOutline.copy(alpha = 0.5f),
                        focusedContainerColor = SlateCard.copy(alpha = AppSurfaceAlpha),
                        unfocusedContainerColor = SlateCard.copy(alpha = AppSurfaceAlpha)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("web_url_input")
                )

                IconButton(
                    onClick = {
                        if (rendererCrashed) recoverWebView() else webViewRef?.reload()
                    },
                    modifier = Modifier.testTag("web_reload_button")
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.cd_reload),
                        tint = InkPrimary
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(QUICK_SITES) { site ->
                    val active = webState.currentUrl.startsWith(site.url.substringBefore("?"))
                    Surface(
                        onClick = { navigateTo(site.url) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) TacticalBlue.copy(alpha = 0.72f) else SlateButton.copy(alpha = AppSurfaceElevatedAlpha),
                        modifier = Modifier.testTag("quick_site_${site.id}")
                    ) {
                        Text(
                            text = stringResource(site.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (loadProgress in 1..99 && !rendererCrashed) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = TacticalBlue,
                trackColor = SlateObsidian,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        // WebView (with full render-process crash recovery)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (rendererCrashed) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SlateVoid.copy(alpha = 0.34f))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = AggressiveAmber,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.web_oom_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.web_oom_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { recoverWebView() },
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalBlue),
                        modifier = Modifier.testTag("web_recover_button")
                    ) {
                        Text(stringResource(R.string.web_oom_reload))
                    }
                }
            } else {
                key(webViewInstanceKey) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                getSettings().apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    mediaPlaybackRequiresUserGesture = true
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    setRendererPriorityPolicy(
                                        WebView.RENDERER_PRIORITY_IMPORTANT,
                                        true
                                    )
                                }

                                addJavascriptInterface(
                                    AndroidChessJsBridge(
                                        onBoardObservedCb = onBoardPayload,
                                        onBoardLostCb = onBoardLost
                                    ),
                                    "AndroidChessHelper"
                                )

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        if (url != null) {
                                            urlInput = url
                                            onUrlChanged(url, view?.title)
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (url != null) {
                                            urlInput = url
                                            onUrlChanged(url, view?.title)
                                        }
                                        if (!rendererCrashed) {
                                            view?.evaluateJavascript(WebBoardBridgeScript.SCRIPT, null)
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?
                                    ): Boolean {
                                        if (view != null) {
                                            cleanupWebView(view)
                                        }
                                        webViewRef = null
                                        rendererCrashed = true
                                        onBoardLost()
                                        return true
                                    }
                                }

                                loadUrl(webState.currentUrl)
                                webViewRef = this
                            }
                        },
                        onRelease = { wv ->
                            if (webViewRef === wv) {
                                webViewRef = null
                            }
                            cleanupWebView(wv)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Docked Collapsible Helper HUD bounded in height so WebView never collapses to 0px
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .background(SlateObsidian.copy(alpha = AppSurfaceElevatedAlpha))
                .border(1.dp, SlateOutline.copy(alpha = 0.42f))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            HelperControlPanel(
                settings = settings,
                isArabic = isArabic,
                headline = webState.headline,
                detail = webState.detail,
                isWarning = webState.isWarning,
                isThinking = webState.isThinking,
                accuracyMean = webState.accuracyMean,
                accuracyCount = webState.accuracyCount,
                debugLines = webState.debugLines,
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
                initialCollapsed = true
            )
        }
    }
}
