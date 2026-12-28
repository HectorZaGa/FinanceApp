package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.theme.FinanceTheme

@Composable
fun PhasePlaceholderScreen(
    title: String,
    subtitle: String,
    phaseLabel: String,
    icon: ImageVector,
    uiState: FinanceAppUiState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        FinanceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(FinanceTheme.colors.surfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = FinanceTheme.colors.accentContent,
                        modifier = Modifier.size(28.dp)
                    )
                }

                StatusPill(
                    text = phaseLabel,
                    textColor = FinanceTheme.colors.accentContent,
                    backgroundColor = FinanceTheme.colors.accentSoft
                )

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                val ws = uiState.activeWorkspace
                val member = uiState.activeMember
                if (ws != null && member != null) {
                    Text(
                        text = "Espacio: ${ws.name} (${ws.currency.symbol}) · Rol activo: ${member.role.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
