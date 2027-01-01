// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp.data.remote

import com.hectorzaga.financeapp.domain.model.ApprovalStatus
import com.hectorzaga.financeapp.domain.model.Category
import com.hectorzaga.financeapp.domain.model.CurrencyCode
import com.hectorzaga.financeapp.domain.model.PaymentMethod
import com.hectorzaga.financeapp.domain.model.Transaction
import com.hectorzaga.financeapp.domain.model.TransactionType
import com.hectorzaga.financeapp.domain.model.Workspace
import com.hectorzaga.financeapp.domain.model.WorkspaceMember
import com.hectorzaga.financeapp.domain.model.WorkspaceRole
import com.hectorzaga.financeapp.domain.model.WorkspaceSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkerSyncClientTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `extractInviteCode parses raw code, https join url, and deep link`() {
        assertEquals("A1B2C3D4", WorkerSyncClient.extractInviteCode("a1b2c3d4"))
        assertEquals(
            "ZX98YT76",
            WorkerSyncClient.extractInviteCode("https://finance.hectorzaga96.workers.dev/join/zx98yt76")
        )
        assertEquals(
            "ABCD1234",
            WorkerSyncClient.extractInviteCode("financeapp://join/abcd1234?ref=qr")
        )
        assertNull(WorkerSyncClient.extractInviteCode("ab"))
        assertNull(WorkerSyncClient.extractInviteCode("   "))
    }

    @Test
    fun `normalizeBaseUrl trims trailing slashes and falls back to default worker`() {
        assertEquals(
            "https://finance.hectorzaga96.workers.dev",
            WorkerSyncClient.normalizeBaseUrl("https://finance.hectorzaga96.workers.dev/")
        )
        assertEquals(
            "https://finance.hectorzaga96.workers.dev",
            WorkerSyncClient.normalizeBaseUrl("   ")
        )
    }

    @Test
    fun `workspace snapshot serializes and deserializes cleanly`() {
        val snapshot = WorkspaceSnapshot(
            version = 1,
            exportedAtMillis = 1735400000000L,
            workspace = Workspace(
                id = "ws-1",
                name = "Hogar",
                currency = CurrencyCode.PEN,
                isShared = true,
                inviteCode = "HOME2026",
                createdBy = "u-admin",
                createdAtMillis = 100L,
                updatedAtMillis = 200L
            ),
            members = listOf(
                WorkspaceMember("ws-1", "u-admin", "Admin", WorkspaceRole.ADMIN, 100L),
                WorkspaceMember("ws-1", "u-editor", "Editor", WorkspaceRole.EDITOR, 150L)
            ),
            categories = listOf(
                Category("c-1", "ws-1", "Servicios", "", "bolt", "#06B6D4", TransactionType.EXPENSE, true)
            ),
            paymentMethods = listOf(
                PaymentMethod("pm-1", "ws-1", "Yape / Plin", "qr_code_2", true)
            ),
            transactions = listOf(
                Transaction(
                    id = "tx-1",
                    workspaceId = "ws-1",
                    type = TransactionType.EXPENSE,
                    description = "Internet mensual",
                    amountCents = 10000L,
                    occurredOnEpochDay = 20450L,
                    categoryId = "c-1",
                    paymentMethodId = "pm-1",
                    notes = "",
                    createdBy = "u-editor",
                    createdByName = "Editor",
                    approvalStatus = ApprovalStatus.PENDING_APPROVAL,
                    createdAtMillis = 180L,
                    updatedAtMillis = 180L
                )
            ),
            recurringTemplates = emptyList(),
            recurringOccurrences = emptyList(),
            occurrencePayments = emptyList(),
            activityLogs = emptyList()
        )

        val encoded = json.encodeToString(snapshot)
        val decoded = json.decodeFromString<WorkspaceSnapshot>(encoded)

        assertEquals(snapshot.workspace.id, decoded.workspace.id)
        assertEquals(snapshot.workspace.inviteCode, decoded.workspace.inviteCode)
        assertEquals(2, decoded.members.size)
        assertEquals(ApprovalStatus.PENDING_APPROVAL, decoded.transactions.first().approvalStatus)
        assertEquals(10000L, decoded.transactions.first().amountCents)
    }
}
