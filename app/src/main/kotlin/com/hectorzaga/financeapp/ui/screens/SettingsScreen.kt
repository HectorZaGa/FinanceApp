package com.hectorzaga.financeapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.ThemeMode
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.SectionLabel
import com.hectorzaga.financeapp.ui.theme.FinanceTheme

@Composable
fun SettingsScreen(
    uiState: FinanceAppUiState,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSaveProfileName: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var nameInput by remember(uiState.localProfile.displayName) {
        mutableStateOf(uiState.localProfile.displayName)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = FinanceTheme.colors.textPrimary
                )
            }
            Text(
                text = "Configuración",
                style = MaterialTheme.typography.headlineMedium,
                color = FinanceTheme.colors.textPrimary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionLabel(text = "APARIENCIA")
                Spacer(modifier = Modifier.height(6.dp))
                FinanceCard {
                    Text(
                        text = "Tema visual",
                        style = MaterialTheme.typography.titleMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Heredado de NFC Bridge con soporte Oscuro, OLED puro y Claro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ThemeMode.DARK to "Oscuro",
                            ThemeMode.OLED to "OLED",
                            ThemeMode.LIGHT to "Claro",
                            ThemeMode.SYSTEM to "Sistema"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = uiState.themePreferences.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            item {
                SectionLabel(text = "PERFIL LOCAL")
                Spacer(modifier = Modifier.height(6.dp))
                FinanceCard {
                    Text(
                        text = "Nombre en este dispositivo",
                        style = MaterialTheme.typography.titleMedium,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        shape = FinanceTheme.inputShape,
                        colors = FinanceTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSaveProfileName(nameInput) },
                        enabled = nameInput.trim().isNotEmpty() && nameInput.trim() != uiState.localProfile.displayName,
                        colors = FinanceTheme.filledButtonColors(),
                        shape = FinanceTheme.inputShape
                    ) {
                        Text("Guardar nombre")
                    }
                }
            }

            item {
                SectionLabel(text = "ESPACIO ACTUAL")
                Spacer(modifier = Modifier.height(6.dp))
                FinanceCard {
                    val ws = uiState.activeWorkspace
                    Text(
                        text = ws?.name ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Categorías iniciales cargadas: ${uiState.categories.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Text(
                        text = "Métodos de pago activos: ${uiState.paymentMethods.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "El CRUD de categorías y métodos de pago se habilitará en la Fase 3.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FinanceTheme.colors.accentContent
                    )
                }
            }
        }
    }
}
