// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.data.remote

import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.InviteLinkResult
import com.hectorzaga.financeapp.domain.model.RemoteInvitePreview
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.model.WorkspaceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class RoomStateResult(
    val revision: Int,
    val snapshot: WorkspaceSnapshot
)

class WorkerSyncClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun checkHealth(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val body = httpRequest("$cleanBase/health", method = "GET")
            val parsed = json.decodeFromString<HealthResponse>(body)
            if (!parsed.ok) throw IllegalStateException("El servidor respondió con ok=false")
            parsed.service ?: "finance-sync-worker"
        }
    }

    suspend fun createInvite(
        baseUrl: String,
        existingCode: String?,
        assignedRole: WorkspaceRole,
        hostUserId: String,
        hostDisplayName: String,
        snapshot: WorkspaceSnapshot
    ): Result<InviteLinkResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val roleStr = assignedRole.name
            val req = CreateInviteRequest(
                code = existingCode?.takeIf { it.isNotBlank() },
                assignedRole = roleStr,
                hostUserId = hostUserId,
                hostDisplayName = hostDisplayName,
                snapshot = snapshot
            )
            val responseBody = httpRequest(
                urlString = "$cleanBase/api/invites",
                method = "POST",
                jsonPayload = json.encodeToString(req)
            )
            val parsed = json.decodeFromString<CreateInviteResponse>(responseBody)
            if (!parsed.ok || parsed.code.isNullOrBlank()) {
                throw IllegalStateException(parsed.error ?: "No se pudo crear el enlace de invitación.")
            }
            InviteLinkResult(
                code = parsed.code,
                assignedRole = runCatching { WorkspaceRole.valueOf(parsed.assignedRole ?: roleStr) }
                    .getOrDefault(WorkspaceRole.EDITOR),
                joinUrl = parsed.joinUrl ?: "$cleanBase/join/${parsed.code}",
                deepLink = parsed.deepLink ?: "financeapp://join/${parsed.code}",
                expiresAtMillis = parsed.expiresAtMillis ?: (System.currentTimeMillis() + 7L * 86_400_000L),
                revision = parsed.revision ?: 1
            )
        }
    }

    suspend fun fetchInvite(
        baseUrl: String,
        rawCodeOrUrl: String
    ): Result<RemoteInvitePreview> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val code = extractInviteCode(rawCodeOrUrl)
                ?: throw IllegalArgumentException("Código o enlace de invitación inválido.")
            val responseBody = httpRequest("$cleanBase/api/invites/$code", method = "GET")
            val parsed = json.decodeFromString<FetchInviteResponse>(responseBody)
            if (!parsed.ok || parsed.invite == null || parsed.snapshot == null) {
                throw IllegalStateException(parsed.error ?: "Invitación no encontrada o expirada.")
            }
            RemoteInvitePreview(
                code = parsed.invite.code,
                workspaceId = parsed.invite.workspaceId,
                workspaceName = parsed.invite.workspaceName,
                currency = runCatching { CurrencyCode.valueOf(parsed.invite.currency) }
                    .getOrDefault(CurrencyCode.PEN),
                assignedRole = runCatching { WorkspaceRole.valueOf(parsed.invite.assignedRole) }
                    .getOrDefault(WorkspaceRole.EDITOR),
                hostDisplayName = parsed.invite.hostDisplayName,
                expiresAtMillis = parsed.invite.expiresAtMillis,
                snapshot = parsed.snapshot
            )
        }
    }

    suspend fun fetchRoomState(
        baseUrl: String,
        roomCode: String
    ): Result<RoomStateResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val cleanCode = extractInviteCode(roomCode)
                ?: throw IllegalArgumentException("Código de sala inválido.")
            val responseBody = httpRequest(
                urlString = "$cleanBase/api/rooms/$cleanCode/state",
                method = "GET"
            )
            val parsed = json.decodeFromString<SyncResponse>(responseBody)
            if (!parsed.ok || parsed.snapshot == null) {
                throw IllegalStateException(parsed.error ?: "No se pudo consultar el espacio.")
            }
            RoomStateResult(
                revision = parsed.revision ?: 0,
                snapshot = parsed.snapshot
            )
        }
    }

    suspend fun leaveRoom(
        baseUrl: String,
        roomCode: String,
        actorId: String,
        actorName: String
    ): Result<RoomStateResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val cleanCode = extractInviteCode(roomCode)
                ?: throw IllegalArgumentException("Código de sala inválido.")
            val req = LeaveRoomRequest(
                actorId = actorId,
                actorName = actorName
            )
            val responseBody = httpRequest(
                urlString = "$cleanBase/api/rooms/$cleanCode/leave",
                method = "POST",
                jsonPayload = json.encodeToString(req)
            )
            val parsed = json.decodeFromString<SyncResponse>(responseBody)
            if (!parsed.ok || parsed.snapshot == null) {
                throw IllegalStateException(parsed.error ?: "No se pudo salir del espacio.")
            }
            RoomStateResult(
                revision = parsed.revision ?: 0,
                snapshot = parsed.snapshot
            )
        }
    }

    suspend fun syncWorkspace(
        baseUrl: String,
        roomCode: String,
        actorId: String,
        actorName: String,
        actorRole: WorkspaceRole,
        localSnapshot: WorkspaceSnapshot,
        isJoin: Boolean = false
    ): Result<RoomStateResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val cleanCode = extractInviteCode(roomCode)
                ?: throw IllegalArgumentException("Código de sala inválido.")
            val req = SyncRequest(
                actorId = actorId,
                actorName = actorName,
                actorRole = actorRole.name,
                isJoin = isJoin,
                snapshot = localSnapshot
            )
            val responseBody = httpRequest(
                urlString = "$cleanBase/api/rooms/$cleanCode/sync",
                method = "POST",
                jsonPayload = json.encodeToString(req)
            )
            val parsed = json.decodeFromString<SyncResponse>(responseBody)
            if (!parsed.ok || parsed.snapshot == null) {
                throw IllegalStateException(parsed.error ?: "No se pudo sincronizar el espacio.")
            }
            RoomStateResult(
                revision = parsed.revision ?: 0,
                snapshot = parsed.snapshot
            )
        }
    }

    private fun httpRequest(
        urlString: String,
        method: String,
        jsonPayload: String? = null
    ): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            if (jsonPayload != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (jsonPayload != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonPayload) }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            if (status !in 200..299) {
                val errMsg = runCatching {
                    json.decodeFromString<ErrorEnvelope>(responseText).error
                }.getOrNull()
                throw IllegalStateException(errMsg ?: "Error HTTP $status al conectar con el Worker.")
            }
            return responseText
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        fun normalizeBaseUrl(raw: String): String =
            raw.trim().trimEnd('/').ifEmpty { "https://finance.hectorzaga96.workers.dev" }

        fun extractInviteCode(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return null
            val candidate = when {
                trimmed.contains("/join/", ignoreCase = true) ->
                    trimmed.substringAfterLast("/join/").substringBefore("?").substringBefore("#")
                trimmed.startsWith("financeapp://join/", ignoreCase = true) ->
                    trimmed.substringAfterLast("/").substringBefore("?")
                else -> trimmed
            }
            val normalized = candidate.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
            return normalized.takeIf { it.length in 4..16 }
        }
    }
}

@Serializable
private data class ErrorEnvelope(val ok: Boolean = false, val error: String? = null)

@Serializable
private data class HealthResponse(val ok: Boolean = false, val service: String? = null)

@Serializable
private data class CreateInviteRequest(
    val code: String? = null,
    val assignedRole: String,
    val hostUserId: String,
    val hostDisplayName: String,
    val snapshot: WorkspaceSnapshot
)

@Serializable
private data class CreateInviteResponse(
    val ok: Boolean = false,
    val code: String? = null,
    val assignedRole: String? = null,
    val joinUrl: String? = null,
    val deepLink: String? = null,
    val expiresAtMillis: Long? = null,
    val revision: Int? = null,
    val error: String? = null
)

@Serializable
private data class WireInvite(
    val code: String,
    val workspaceId: String,
    val workspaceName: String,
    val currency: String,
    val assignedRole: String,
    val hostUserId: String,
    val hostDisplayName: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long
)

@Serializable
private data class FetchInviteResponse(
    val ok: Boolean = false,
    val invite: WireInvite? = null,
    val snapshot: WorkspaceSnapshot? = null,
    val error: String? = null
)

@Serializable
private data class LeaveRoomRequest(
    val actorId: String,
    val actorName: String
)

@Serializable
private data class SyncRequest(
    val actorId: String,
    val actorName: String,
    val actorRole: String,
    val isJoin: Boolean = false,
    val snapshot: WorkspaceSnapshot
)

@Serializable
private data class SyncResponse(
    val ok: Boolean = false,
    val revision: Int? = null,
    val snapshot: WorkspaceSnapshot? = null,
    val error: String? = null
)
