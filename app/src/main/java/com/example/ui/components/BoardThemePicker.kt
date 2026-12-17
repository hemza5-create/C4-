package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chess.BoardTheme
import com.example.ui.theme.AppSurfaceAlpha
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TacticalBlue
import com.example.ui.theme.TacticalBlueDim
import com.example.ui.theme.TacticalBlueLight

@Composable
fun BoardThemeMiniPreview(
    theme: BoardTheme,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val (rawLightSq, rawDarkSq) = theme.squareColors()
    val lightSq = rawLightSq.copy(alpha = AppSurfaceAlpha)
    val darkSq = rawDarkSq.copy(alpha = AppSurfaceAlpha)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, SlateOutline.copy(alpha = AppSurfaceAlpha), RoundedCornerShape(8.dp))
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f).height(size / 2).background(lightSq))
                Box(modifier = Modifier.weight(1f).height(size / 2).background(darkSq))
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f).height(size / 2).background(darkSq))
                Box(modifier = Modifier.weight(1f).height(size / 2).background(lightSq))
            }
        }
    }
}

@Composable
fun BoardAppearanceSheetContent(
    selectedTheme: BoardTheme,
    isArabic: Boolean,
    onSelectTheme: (BoardTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("board_appearance_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = TacticalBlueLight,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = stringResource(R.string.board_appearance_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                Text(
                    text = stringResource(R.string.board_appearance_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        val rows = BoardTheme.entries.chunked(2)
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { theme ->
                    val selected = theme == selectedTheme
                    Surface(
                        onClick = { onSelectTheme(theme) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) TacticalBlueDim.copy(alpha = 0.52f) else SlateObsidian.copy(alpha = AppSurfaceAlpha),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) TacticalBlueLight else SlateOutline.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("board_theme_${theme.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BoardThemeMiniPreview(theme = theme, size = 38.dp)
                            Text(
                                text = theme.label(isArabic),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = InkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(TacticalBlue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = InkPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun BoardThemeCarousel(
    selectedTheme: BoardTheme,
    isArabic: Boolean,
    onSelectTheme: (BoardTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        items(BoardTheme.entries) { theme ->
            val selected = theme == selectedTheme
            Surface(
                onClick = { onSelectTheme(theme) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) TacticalBlueDim.copy(alpha = 0.52f) else SlateObsidian.copy(alpha = AppSurfaceAlpha),
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) TacticalBlueLight else SlateOutline.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .testTag("controls_board_theme_${theme.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BoardThemeMiniPreview(theme = theme, size = 32.dp)
                    Text(
                        text = theme.label(isArabic),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = InkPrimary
                    )
                }
            }
        }
    }
}
