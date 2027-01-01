// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hectorzaga.financeapp.ui.theme.FinanceTheme

private data class LanguageOption(
    val code: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector? = null,
    val textBadge: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageBottomSheet(
    currentLanguageCode: String,
    onLanguageSelected: (String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableLanguages = listOf(
        LanguageOption(
            code = "system",
            title = "Sistema",
            subtitle = "Seguir el idioma configurado en Android",
            icon = Icons.Rounded.Settings
        ),
        LanguageOption(
            code = "es",
            title = "Español",
            subtitle = "Español (Perú / Latinoamérica)",
            textBadge = "ES"
        ),
        LanguageOption(
            code = "en",
            title = "English",
            subtitle = "English (United States)",
            textBadge = "EN"
        )
    )

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = FinanceTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Idioma de la aplicación",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                )
                Text(
                    text = "Elige el idioma preferido para la interfaz y los formatos de fecha.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                availableLanguages.forEach { option ->
                    val isSelected = option.code.equals(currentLanguageCode, ignoreCase = true)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onLanguageSelected(option.code)
                                onDismissRequest()
                            },
                        color = if (isSelected) FinanceTheme.colors.accentSoft else FinanceTheme.colors.surfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) FinanceTheme.colors.accentOutline else FinanceTheme.colors.outlineGhost
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) FinanceTheme.colors.accentSoft
                                            else FinanceTheme.colors.surfaceElevated
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (option.icon != null) {
                                        Icon(
                                            imageVector = option.icon,
                                            contentDescription = null,
                                            tint = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else if (!option.textBadge.isNullOrBlank()) {
                                        Text(
                                            text = option.textBadge,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FinanceTheme.colors.textMuted,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (FinanceTheme.colors.hasLowSurfaceContrast) {
                                                Modifier.border(1.dp, FinanceTheme.colors.accentOutline, CircleShape)
                                            } else Modifier
                                        )
                                        .background(FinanceTheme.colors.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Seleccionado",
                                        tint = FinanceTheme.colors.onAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
