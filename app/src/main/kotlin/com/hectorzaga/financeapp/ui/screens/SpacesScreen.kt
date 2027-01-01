// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hectorzaga.financeapp.domain.model.InviteLinkResult
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.ui.FinanceAppUiState
import com.hectorzaga.financeapp.ui.components.CategoryIconHelper
import com.hectorzaga.financeapp.ui.components.FinanceCard
import com.hectorzaga.financeapp.ui.components.FinanceDropdownMenu
import com.hectorzaga.financeapp.ui.components.QrCodeUtils
import com.hectorzaga.financeapp.ui.components.SectionLabel
import com.hectorzaga.financeapp.ui.components.StatusPill
import com.hectorzaga.financeapp.ui.theme.FinanceTheme

@Composable
fun SpacesScreen(
    uiState: FinanceAppUiState,
    onSelectWorkspace: (String) -> Unit,
    onOpenCreateWorkspace: () -> Unit,
    onRenameWorkspace: (String) -> Unit,
    onDeleteWorkspace: (String) -> Unit,
    onUpdateMemberRole: (String, WorkspaceRole) -> Unit,
    onRemoveMember: (String) -> Unit,
    onCreateRemoteInvite: (WorkspaceRole) -> Unit,
    onDismissInviteLink: () -> Unit,
    onResolveRemoteInvite: (String) -> Unit,
    onSyncActiveWorkspace: () -> Unit,
    onEmitMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeWorkspace = uiState.activeWorkspace ?: return
    val activeMember = uiState.activeMember
    val isAdmin = activeMember?.role?.canManageWorkspace == true

    var showCreateInviteSheet by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var workspaceToDelete by remember { mutableStateOf<Workspace?>(null) }
    var memberToRemove by remember { mutableStateOf<WorkspaceMember?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionLabel(text = "ESPACIO ACTIVO")
            Spacer(modifier = Modifier.height(6.dp))
            FinanceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = activeWorkspace.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = FinanceTheme.colors.textPrimary
                            )
                            if (isAdmin) {
                                IconButton(
                                    onClick = { showRenameDialog = true },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Renombrar espacio",
                                        tint = FinanceTheme.colors.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Moneda fija: ${activeWorkspace.currency.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FinanceTheme.colors.textMuted
                        )
                    }
                    StatusPill(
                        text = if (activeWorkspace.isShared || uiState.members.size > 1) "Compartido" else "Individual",
                        textColor = FinanceTheme.colors.positive,
                        backgroundColor = FinanceTheme.colors.positiveSoft
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                uiState.members.forEachIndexed { index, member ->
                    if (index > 0) Spacer(modifier = Modifier.height(10.dp))
                    MemberRow(
                        member = member,
                        isOwner = member.userId == uiState.localProfile.userId,
                        canManage = isAdmin,
                        avatarColor = avatarPaletteColor(index),
                        onChangeRole = { newRole -> onUpdateMemberRole(member.userId, newRole) },
                        onRemove = { memberToRemove = member }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Los editores pueden registrar movimientos y pagos, pero quedan pendientes hasta que un Admin los apruebe.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            }
        }

        // Vinculación remota entre Androids vía Cloudflare Worker
        item {
            SectionLabel(text = "VINCULACIÓN REMOTA (CLOUDFLARE WORKER)")
            Spacer(modifier = Modifier.height(6.dp))
            FinanceCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(FinanceTheme.colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = FinanceTheme.colors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeWorkspace.inviteCode != null) {
                                "Sala vinculada: ${activeWorkspace.inviteCode}"
                            } else {
                                "Conectar con otros teléfonos Android"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = FinanceTheme.colors.textPrimary
                        )
                        Text(
                            text = if (activeWorkspace.inviteCode != null) {
                                "Sincronización automática activa"
                            } else {
                                "Vincula otros dispositivos con QR o código"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeWorkspace.inviteCode != null) {
                                FinanceTheme.colors.positive
                            } else {
                                FinanceTheme.colors.textMuted
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (uiState.isSyncBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = FinanceTheme.colors.accentContent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isAdmin) {
                        Button(
                            onClick = { showCreateInviteSheet = true },
                            enabled = !uiState.isSyncBusy,
                            colors = FinanceTheme.filledButtonColors(),
                            border = FinanceTheme.filledButtonBorder(),
                            shape = FinanceTheme.inputShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Invitar QR",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showJoinDialog = true },
                        enabled = !uiState.isSyncBusy,
                        shape = FinanceTheme.inputShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Unirse",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (activeWorkspace.inviteCode != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onSyncActiveWorkspace,
                        enabled = !uiState.isSyncBusy,
                        colors = FinanceTheme.filledButtonColors(),
                        border = FinanceTheme.filledButtonBorder(),
                        shape = FinanceTheme.inputShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sincronizar ahora",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(text = "TUS ESPACIOS (${uiState.workspaces.size})")
                TextButton(onClick = onOpenCreateWorkspace) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nuevo espacio")
                }
            }
        }

        items(uiState.workspaces, key = { it.id }) { ws ->
            val isSelected = ws.id == activeWorkspace.id
            FinanceCard(onClick = { onSelectWorkspace(ws.id) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ws.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = FinanceTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val remoteTag = ws.inviteCode?.let { " · Sala $it" } ?: ""
                        Text(
                            text = "${ws.currency.symbol} · ${ws.currency.name}$remoteTag",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FinanceTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Activo",
                                tint = FinanceTheme.colors.accentContent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (uiState.workspaces.size > 1 || !ws.inviteCode.isNullOrBlank()) {
                            IconButton(
                                onClick = { workspaceToDelete = ws },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = if (ws.inviteCode != null) "Salir y eliminar espacio" else "Eliminar espacio",
                                    tint = FinanceTheme.colors.negative,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showRenameDialog) {
        var newName by remember(activeWorkspace.name) { mutableStateOf(activeWorkspace.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Renombrar espacio",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nombre del espacio") },
                    singleLine = true,
                    shape = FinanceTheme.inputShape,
                    colors = FinanceTheme.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameWorkspace(newName)
                        showRenameDialog = false
                    },
                    enabled = newName.trim().isNotEmpty() && newName.trim() != activeWorkspace.name,
                    colors = FinanceTheme.filledButtonColors(),
                    shape = FinanceTheme.inputShape
                ) { Text("Guardar") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showRenameDialog = false }, shape = FinanceTheme.inputShape) {
                    Text("Cancelar")
                }
            }
        )
    }

    workspaceToDelete?.let { targetWs ->
        val isRemoteShared = !targetWs.inviteCode.isNullOrBlank()
        AlertDialog(
            onDismissRequest = { workspaceToDelete = null },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = if (isRemoteShared) "Salir del espacio" else "Eliminar espacio",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = if (isRemoteShared) {
                        "¿Seguro que deseas salir de \"${targetWs.name}\"? Dejarás de aparecer como miembro para todos los participantes y se quitará de este dispositivo."
                    } else {
                        "¿Seguro que deseas eliminar \"${targetWs.name}\" y todos sus movimientos, categorías y fijos guardados en este dispositivo?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteWorkspace(targetWs.id)
                        workspaceToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FinanceTheme.colors.negative,
                        contentColor = Color.White
                    ),
                    shape = FinanceTheme.inputShape
                ) { Text(if (isRemoteShared) "Salir" else "Eliminar") }
            },
            dismissButton = {
                OutlinedButton(onClick = { workspaceToDelete = null }, shape = FinanceTheme.inputShape) {
                    Text("Cancelar")
                }
            }
        )
    }

    memberToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { memberToRemove = null },
            containerColor = FinanceTheme.colors.surfaceCard,
            title = {
                Text(
                    text = "Eliminar miembro",
                    style = MaterialTheme.typography.titleLarge,
                    color = FinanceTheme.colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "¿Seguro que deseas quitar a \"${target.displayName}\" de este espacio financiero?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FinanceTheme.colors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveMember(target.userId)
                        memberToRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FinanceTheme.colors.negative,
                        contentColor = Color.White
                    ),
                    shape = FinanceTheme.inputShape
                ) { Text("Eliminar") }
            },
            dismissButton = {
                OutlinedButton(onClick = { memberToRemove = null }, shape = FinanceTheme.inputShape) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showCreateInviteSheet) {
        CreateRemoteInviteSheet(
            workspaceName = activeWorkspace.name,
            onDismiss = { showCreateInviteSheet = false },
            onConfirm = { role ->
                showCreateInviteSheet = false
                onCreateRemoteInvite(role)
            }
        )
    }

    if (showJoinDialog) {
        JoinRemoteWorkspaceDialog(
            onDismiss = { showJoinDialog = false },
            onScanQr = {
                showJoinDialog = false
                QrCodeUtils.launchQrScanner(
                    context = context,
                    onScanned = { raw -> onResolveRemoteInvite(raw) },
                    onError = { err -> onEmitMessage(err) }
                )
            },
            onSubmitCode = { code ->
                showJoinDialog = false
                onResolveRemoteInvite(code)
            }
        )
    }

    uiState.activeInviteLink?.let { invite ->
        ShareInviteSheet(
            invite = invite,
            workspaceName = activeWorkspace.name,
            onDismiss = onDismissInviteLink,
            onCopy = { text ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Enlace FinanceApp", text))
                onEmitMessage("Enlace copiado al portapapeles")
            },
            onShare = { text ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Únete a ${activeWorkspace.name} en FinanceApp")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Únete a mi espacio financiero \"${activeWorkspace.name}\" en FinanceApp:\n$text\nCódigo: ${invite.code}"
                    )
                }
                val chooser = Intent.createChooser(intent, "Compartir invitación").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareInviteSheet(
    invite: InviteLinkResult,
    workspaceName: String,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    val qrBitmap = remember(invite.joinUrl) { QrCodeUtils.generateQrBitmap(invite.joinUrl, 512) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FinanceTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = "Rol: ${roleShortLabel(invite.assignedRole)}",
                    textColor = FinanceTheme.colors.accentContent,
                    backgroundColor = FinanceTheme.colors.accentSoft
                )
                StatusPill(
                    text = "Auto-sync activo",
                    textColor = FinanceTheme.colors.positive,
                    backgroundColor = FinanceTheme.colors.positiveSoft
                )
            }

            Text(
                text = "Invitación remota lista",
                style = MaterialTheme.typography.titleLarge,
                color = FinanceTheme.colors.textPrimary
            )
            Text(
                text = "Escanea este QR o comparte el enlace para unirse a \"$workspaceName\". Cuando se una, aparecerá automáticamente en tu espacio.",
                style = MaterialTheme.typography.bodyMedium,
                color = FinanceTheme.colors.textMuted,
                textAlign = TextAlign.Center
            )

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(14.dp)
                ) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "Código QR de invitación",
                        modifier = Modifier.size(210.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(FinanceTheme.colors.surfaceElevated)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = invite.code,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = invite.joinUrl,
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.accentContent,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onCopy(invite.joinUrl) },
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copiar")
                }
                Button(
                    onClick = { onShare(invite.joinUrl) },
                    colors = FinanceTheme.filledButtonColors(),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Compartir")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateRemoteInviteSheet(
    workspaceName: String,
    onDismiss: () -> Unit,
    onConfirm: (WorkspaceRole) -> Unit
) {
    var selectedRole by remember { mutableStateOf(WorkspaceRole.EDITOR) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FinanceTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FinanceTheme.colors.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = FinanceTheme.colors.accentContent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Invitar a \"$workspaceName\"",
                        style = MaterialTheme.typography.titleLarge,
                        color = FinanceTheme.colors.textPrimary
                    )
                    Text(
                        text = "Elige el rol que recibirá quien escanee el QR o abra el enlace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InviteRoleOptionCard(
                    role = WorkspaceRole.ADMIN,
                    title = "Admin",
                    subtitle = "Control total del espacio, categorías, miembros y aprobaciones.",
                    icon = Icons.Rounded.AdminPanelSettings,
                    badgeText = null,
                    selected = selectedRole == WorkspaceRole.ADMIN,
                    onClick = { selectedRole = WorkspaceRole.ADMIN }
                )
                InviteRoleOptionCard(
                    role = WorkspaceRole.EDITOR,
                    title = "Editor",
                    subtitle = "Puede registrar movimientos y pagos sujetos a tu aprobación.",
                    icon = Icons.Rounded.EditNote,
                    badgeText = "Recomendado",
                    selected = selectedRole == WorkspaceRole.EDITOR,
                    onClick = { selectedRole = WorkspaceRole.EDITOR }
                )
                InviteRoleOptionCard(
                    role = WorkspaceRole.VIEWER,
                    title = "Lector",
                    subtitle = "Solo consulta movimientos, fijos y estadísticas sin editar.",
                    icon = Icons.Rounded.Visibility,
                    badgeText = null,
                    selected = selectedRole == WorkspaceRole.VIEWER,
                    onClick = { selectedRole = WorkspaceRole.VIEWER }
                )
            }

            Surface(
                color = FinanceTheme.colors.surfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = FinanceTheme.colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Válido por 7 días. Al unirse, la persona y sus cambios aparecerán automáticamente.",
                        style = MaterialTheme.typography.labelMedium,
                        color = FinanceTheme.colors.textMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = { onConfirm(selectedRole) },
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Crear enlace y QR")
                }
            }
        }
    }
}

@Composable
private fun InviteRoleOptionCard(
    role: WorkspaceRole,
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        FinanceTheme.colors.accentSoft.copy(alpha = 0.55f)
    } else {
        FinanceTheme.colors.surfaceElevated
    }
    val borderColor = if (selected) {
        FinanceTheme.colors.accentOutline
    } else {
        FinanceTheme.colors.outlineGhost
    }
    val iconTint = when {
        selected -> FinanceTheme.colors.accentContent
        role == WorkspaceRole.EDITOR -> FinanceTheme.colors.pending
        else -> FinanceTheme.colors.textMuted
    }

    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) FinanceTheme.colors.accentSoft
                        else FinanceTheme.colors.surfaceCard
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = FinanceTheme.colors.textPrimary
                    )
                    if (badgeText != null) {
                        StatusPill(
                            text = badgeText,
                            textColor = FinanceTheme.colors.accentContent,
                            backgroundColor = FinanceTheme.colors.accentSoft
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = FinanceTheme.colors.textMuted
                )
            }

            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) FinanceTheme.colors.accentContent else FinanceTheme.colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JoinRemoteWorkspaceDialog(
    onDismiss: () -> Unit,
    onScanQr: () -> Unit,
    onSubmitCode: (String) -> Unit
) {
    var codeOrUrl by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FinanceTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FinanceTheme.colors.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        tint = FinanceTheme.colors.accentContent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Unirse a un espacio",
                        style = MaterialTheme.typography.titleLarge,
                        color = FinanceTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Escanea el QR o pega el código de invitación.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceTheme.colors.textMuted
                    )
                }
            }

            OutlinedButton(
                onClick = onScanQr,
                shape = FinanceTheme.inputShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Escanear código QR",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedTextField(
                value = codeOrUrl,
                onValueChange = { codeOrUrl = it },
                label = { Text("O pega código / enlace") },
                placeholder = { Text("Ej. A1B2C3D4") },
                singleLine = true,
                shape = FinanceTheme.inputShape,
                colors = FinanceTheme.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = FinanceTheme.inputShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Text(
                        text = "Cancelar",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { onSubmitCode(codeOrUrl) },
                    enabled = codeOrUrl.trim().length >= 4,
                    colors = FinanceTheme.filledButtonColors(),
                    border = FinanceTheme.filledButtonBorder(),
                    shape = FinanceTheme.inputShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                ) {
                    Text(
                        text = "Buscar",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberRow(
    member: WorkspaceMember,
    isOwner: Boolean,
    canManage: Boolean,
    avatarColor: Color,
    onChangeRole: (WorkspaceRole) -> Unit,
    onRemove: () -> Unit
) {
    var roleMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isOwner) FinanceTheme.colors.surfaceElevated else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(avatarColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CategoryIconHelper.profileIconFor(member.avatarIconKey),
                contentDescription = null,
                tint = avatarColor,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = member.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = FinanceTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isOwner) {
                    StatusPill(
                        text = "Tú",
                        textColor = FinanceTheme.colors.accentContent,
                        backgroundColor = FinanceTheme.colors.accentSoft
                    )
                }
            }
            Text(
                text = roleDescription(member.role),
                style = MaterialTheme.typography.bodyMedium,
                color = FinanceTheme.colors.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            StatusPill(
                text = roleShortLabel(member.role),
                textColor = when (member.role) {
                    WorkspaceRole.ADMIN -> FinanceTheme.colors.accentContent
                    WorkspaceRole.EDITOR -> FinanceTheme.colors.pending
                    WorkspaceRole.VIEWER -> FinanceTheme.colors.textMuted
                },
                backgroundColor = when (member.role) {
                    WorkspaceRole.ADMIN -> FinanceTheme.colors.accentSoft
                    WorkspaceRole.EDITOR -> FinanceTheme.colors.pendingSoft
                    WorkspaceRole.VIEWER -> FinanceTheme.colors.surfaceElevated
                },
                modifier = if (canManage && !isOwner) {
                    Modifier.clickable { roleMenuExpanded = true }
                } else {
                    Modifier
                }
            )
            FinanceDropdownMenu(
                expanded = roleMenuExpanded,
                onDismissRequest = { roleMenuExpanded = false }
            ) {
                WorkspaceRole.entries.forEach { role ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = roleShortLabel(role),
                                color = if (role == member.role) FinanceTheme.colors.accentContent else FinanceTheme.colors.textPrimary
                            )
                        },
                        onClick = {
                            roleMenuExpanded = false
                            onChangeRole(role)
                        }
                    )
                }
            }
        }

        if (canManage && !isOwner) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Eliminar miembro",
                    tint = FinanceTheme.colors.negative,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun roleShortLabel(role: WorkspaceRole): String = when (role) {
    WorkspaceRole.ADMIN -> "Admin"
    WorkspaceRole.EDITOR -> "Editor"
    WorkspaceRole.VIEWER -> "Lector"
}

private fun roleDescription(role: WorkspaceRole): String = when (role) {
    WorkspaceRole.ADMIN -> "Control total y aprobaciones"
    WorkspaceRole.EDITOR -> "Registra con aprobación de Admin"
    WorkspaceRole.VIEWER -> "Solo consulta"
}

private fun avatarPaletteColor(index: Int): Color {
    val palette = listOf(
        Color(0xFF64748B),
        Color(0xFF14B8A6),
        Color(0xFF8B5CF6),
        Color(0xFFF59E0B),
        Color(0xFF3B82F6)
    )
    return palette[index % palette.size]
}
