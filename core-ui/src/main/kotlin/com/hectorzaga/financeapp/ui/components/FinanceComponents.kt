// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.ui.theme.FinanceTheme
import kotlin.math.abs

data class NavTabItem(
    val label: String,
    val icon: ImageVector
)

/**
 * Barra de navegación inferior deslizante inspirada en `ToolsSlidingNavigationBar` de NFC Bridge.
 */
@Composable
fun FinanceSlidingNavigationBar(
    tabs: List<NavTabItem>,
    animatedPageOffsetProvider: () -> Float,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabCount = tabs.size
    if (tabCount == 0) return

    val density = LocalDensity.current
    val pillWidth = 56.dp
    val pillHeight = 32.dp
    val pillWidthPx = with(density) { pillWidth.toPx() }
    var barWidthPx by remember { mutableIntStateOf(0) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = FinanceTheme.colors.surfaceCard
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = FinanceTheme.colors.outlineGhost, thickness = 1.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .onSizeChanged { barWidthPx = it.width }
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .graphicsLayer {
                            if (barWidthPx <= 0) return@graphicsLayer
                            val tabWidthPx = barWidthPx.toFloat() / tabCount
                            val clamped = animatedPageOffsetProvider().coerceIn(0f, (tabCount - 1).toFloat())
                            translationX = (tabWidthPx * clamped) + (tabWidthPx - pillWidthPx) / 2f
                        }
                        .size(width = pillWidth, height = pillHeight)
                        .clip(RoundedCornerShape(16.dp))
                        .background(FinanceTheme.colors.accentSoft)
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selectionFraction by remember(tabCount, index) {
                            derivedStateOf {
                                val clamped = animatedPageOffsetProvider().coerceIn(0f, (tabCount - 1).toFloat())
                                (1f - abs(clamped - index)).coerceIn(0f, 1f)
                            }
                        }
                        val tintColor = lerp(
                            FinanceTheme.colors.textMuted,
                            FinanceTheme.colors.accentContent,
                            selectionFraction
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onTabSelected(index) }
                                )
                                .padding(top = 10.dp, bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Top
                        ) {
                            Box(
                                modifier = Modifier.size(width = pillWidth, height = pillHeight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tintColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selectionFraction > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                color = tintColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FinanceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.let { base ->
            if (onClick != null) base.clip(FinanceTheme.cardShape).clickable(onClick = onClick) else base
        },
        shape = FinanceTheme.cardShape,
        color = FinanceTheme.colors.surfaceCard,
        border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = FinanceTheme.colors.accentContent,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}
