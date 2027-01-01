// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.ui.theme.FinanceTheme

/**
 * Botón píldora uniforme para filtros desplegables (Categoría, Usuario, Orden, etc.).
 */
@Composable
fun FinanceFilterButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTintOverride: Color? = null
) {
    Surface(
        color = if (active) FinanceTheme.colors.accentSoft else FinanceTheme.colors.surfaceCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) FinanceTheme.colors.accentOutline else FinanceTheme.colors.outlineGhost
        ),
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTintOverride
                    ?: if (active) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = if (active) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Menú desplegable estilizado acorde a FinanceTheme, con altura máxima y scroll automático.
 */
@Composable
fun FinanceDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 280.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = FinanceTheme.colors.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, FinanceTheme.colors.outlineGhost),
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .widthIn(min = 190.dp, max = 260.dp)
            .heightIn(max = maxHeight),
        content = content
    )
}

@Composable
fun CategoryFilterDropdown(
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedCategory = remember(categories, selectedCategoryId) {
        categories.firstOrNull { it.id == selectedCategoryId }
    }
    val selectedColor = remember(selectedCategory) {
        selectedCategory?.let { CategoryIconHelper.parseColor(it.colorHex) }
    }

    Box(modifier = modifier) {
        FinanceFilterButton(
            icon = selectedCategory?.let { CategoryIconHelper.iconFor(it.iconKey) } ?: Icons.Rounded.FilterList,
            label = selectedCategory?.name ?: "Categoría",
            active = selectedCategory != null,
            iconTintOverride = selectedColor,
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        )
        FinanceDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(FinanceTheme.colors.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = FinanceTheme.colors.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                },
                text = {
                    Text(
                        text = "Todas las categorías",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedCategoryId == null) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedCategoryId == null) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = if (selectedCategoryId == null) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = FinanceTheme.colors.accentContent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                onClick = {
                    expanded = false
                    onSelect(null)
                }
            )
            categories.forEach { cat ->
                val catColor = CategoryIconHelper.parseColor(cat.colorHex)
                val isSelected = cat.id == selectedCategoryId
                DropdownMenuItem(
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(catColor.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryIconHelper.iconFor(cat.iconKey),
                                contentDescription = null,
                                tint = catColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    },
                    text = {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = FinanceTheme.colors.accentContent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(cat.id)
                    }
                )
            }
        }
    }
}

@Composable
fun MemberFilterDropdown(
    members: List<WorkspaceMember>,
    selectedAuthorId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = members.firstOrNull { it.userId == selectedAuthorId }?.displayName

    Box(modifier = modifier) {
        FinanceFilterButton(
            icon = Icons.Rounded.Person,
            label = selectedName ?: "Usuario",
            active = selectedAuthorId != null,
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        )
        FinanceDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = FinanceTheme.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                text = {
                    Text(
                        text = "Todos los usuarios",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedAuthorId == null) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedAuthorId == null) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary
                    )
                },
                trailingIcon = if (selectedAuthorId == null) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = FinanceTheme.colors.accentContent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                onClick = {
                    expanded = false
                    onSelect(null)
                }
            )
            members.forEach { m ->
                val isSelected = m.userId == selectedAuthorId
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = {
                        Text(
                            text = m.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = FinanceTheme.colors.accentContent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(m.userId)
                    }
                )
            }
        }
    }
}
