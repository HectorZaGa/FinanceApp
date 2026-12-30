import { DurableObject } from "cloudflare:workers";

export interface Env {
  WORKSPACES: DurableObjectNamespace<WorkspaceHub>;
}

interface WorkspaceSnapshot {
  version: number;
  exportedAtMillis: number;
  workspace: {
    id: string;
    name: string;
    currency: string;
    isShared: boolean;
    inviteCode?: string | null;
    createdBy: string;
    createdAtMillis: number;
    updatedAtMillis: number;
  };
  members: Array<{
    workspaceId: string;
    userId: string;
    displayName: string;
    role: string;
    joinedAtMillis: number;
    avatarIconKey?: string;
  }>;
  removedMemberIds?: string[];
  categories: Array<{ id: string; [key: string]: unknown }>;
  paymentMethods: Array<{ id: string; [key: string]: unknown }>;
  transactions: Array<{
    id: string;
    updatedAtMillis: number;
    approvalStatus: string;
    [key: string]: unknown;
  }>;
  recurringTemplates: Array<{
    id: string;
    updatedAtMillis: number;
    [key: string]: unknown;
  }>;
  recurringOccurrences: Array<{
    id: string;
    updatedAtMillis: number;
    [key: string]: unknown;
  }>;
  occurrencePayments: Array<{
    id: string;
    createdAtMillis: number;
    approvalStatus: string;
    [key: string]: unknown;
  }>;
  activityLogs: Array<{
    id: string;
    createdAtMillis: number;
    [key: string]: unknown;
  }>;
}

interface StoredInvite {
  code: string;
  workspaceId: string;
  workspaceName: string;
  currency: string;
  assignedRole: "ADMIN" | "EDITOR" | "VIEWER";
  hostUserId: string;
  hostDisplayName: string;
  createdAtMillis: number;
  expiresAtMillis: number;
}

interface RoomState {
  code: string;
  revision: number;
  invite: StoredInvite;
  snapshot: WorkspaceSnapshot;
  updatedAtMillis: number;
}

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
};

function jsonResponse(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
    },
  });
}

function normalizeCode(raw: string): string {
  return raw.trim().toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 16);
}

function renderJoinHtml(code: string, origin: string): string {
  const safeCode = normalizeCode(code);
  const deepLink = `financeapp://join/${safeCode}`;
  const fullUrl = `${origin}/join/${safeCode}`;
  return `<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>FinanceApp — Unirse al espacio</title>
  <style>
    :root { color-scheme: dark; }
    body {
      margin: 0;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: #121212;
      color: #f3f0ef;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      padding: 20px;
      box-sizing: border-box;
    }
    .card {
      width: 100%;
      max-width: 420px;
      background: #1e1e1e;
      border: 1px solid #313030;
      border-radius: 16px;
      padding: 24px;
      text-align: center;
    }
    .pill {
      display: inline-block;
      background: #16243d;
      color: #3b82f6;
      border-radius: 999px;
      padding: 4px 12px;
      font-size: 12px;
      font-weight: 600;
      margin-bottom: 12px;
    }
    h1 { margin: 0 0 8px; font-size: 20px; }
    p { margin: 0 0 18px; color: #adabaa; font-size: 14px; line-height: 1.5; }
    .code {
      background: #262626;
      border: 1px solid #313030;
      border-radius: 12px;
      padding: 12px;
      font-family: monospace;
      font-size: 22px;
      letter-spacing: 3px;
      font-weight: 700;
      margin-bottom: 18px;
    }
    .btn {
      display: block;
      width: 100%;
      box-sizing: border-box;
      background: #3b82f6;
      color: #ffffff;
      text-decoration: none;
      font-weight: 600;
      padding: 13px 16px;
      border-radius: 14px;
      margin-bottom: 10px;
      border: none;
      font-size: 15px;
      cursor: pointer;
    }
    .btn-secondary {
      background: #262626;
      color: #f3f0ef;
      border: 1px solid #313030;
    }
    .hint { font-size: 12px; color: #adabaa; margin-top: 10px; }
  </style>
</head>
<body>
  <div class="card">
    <div class="pill">FinanceApp · Invitación remota</div>
    <h1>Unirse a un espacio financiero</h1>
    <p>Abre este enlace desde tu teléfono Android con FinanceApp instalado para vincularte al espacio compartido.</p>
    <div class="code" id="inviteCode">${safeCode}</div>
    <a class="btn" href="${deepLink}">Abrir en FinanceApp</a>
    <button class="btn btn-secondary" onclick="copyCode()">Copiar código</button>
    <div class="hint" id="status">Enlace: ${fullUrl}</div>
  </div>
  <script>
    function copyCode() {
      navigator.clipboard?.writeText("${safeCode}").then(() => {
        document.getElementById("status").textContent = "Código copiado: ${safeCode}";
      });
    }
  </script>
</body>
</html>`;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";

    if (request.method === "GET" && (path === "/" || path === "/health")) {
      return jsonResponse({
        ok: true,
        service: "finance-sync-worker",
        version: "1.0.0",
        timestamp: Date.now(),
      });
    }

    if (request.method === "GET" && path.startsWith("/join/")) {
      const code = normalizeCode(path.slice("/join/".length));
      if (!code) {
        return new Response("Código de invitación inválido.", { status: 400 });
      }
      return new Response(renderJoinHtml(code, url.origin), {
        status: 200,
        headers: { "Content-Type": "text/html; charset=utf-8" },
      });
    }

    if (request.method === "POST" && path === "/api/invites") {
      const body = (await request.json().catch(() => null)) as {
        code?: string;
        assignedRole?: "ADMIN" | "EDITOR" | "VIEWER";
        hostUserId?: string;
        hostDisplayName?: string;
        snapshot?: WorkspaceSnapshot;
      } | null;

      if (!body || !body.snapshot?.workspace?.id || !body.hostUserId) {
        return jsonResponse({ ok: false, error: "Payload de invitación incompleto." }, 400);
      }

      const code = normalizeCode(
        body.code || crypto.randomUUID().replace(/-/g, "").slice(0, 8)
      );
      const normalizedRole: "ADMIN" | "EDITOR" | "VIEWER" =
        body.assignedRole === "ADMIN"
          ? "ADMIN"
          : body.assignedRole === "VIEWER"
            ? "VIEWER"
            : "EDITOR";
      const id = env.WORKSPACES.idFromName(code);
      const stub = env.WORKSPACES.get(id);
      return stub.createOrRefreshInvite(
        code,
        normalizedRole,
        body.hostUserId,
        body.hostDisplayName || "Admin",
        body.snapshot,
        url.origin
      );
    }

    if (request.method === "GET" && path.startsWith("/api/invites/")) {
      const code = normalizeCode(path.slice("/api/invites/".length));
      if (!code) return jsonResponse({ ok: false, error: "Código inválido." }, 400);
      const stub = env.WORKSPACES.get(env.WORKSPACES.idFromName(code));
      return stub.getInvite();
    }

    if (path.startsWith("/api/rooms/")) {
      const rest = path.slice("/api/rooms/".length);
      const [rawCode, action] = rest.split("/");
      const code = normalizeCode(rawCode || "");
      if (!code) return jsonResponse({ ok: false, error: "Código de sala inválido." }, 400);
      const stub = env.WORKSPACES.get(env.WORKSPACES.idFromName(code));

      if (request.method === "GET" && action === "state") {
        return stub.getState();
      }
      if (request.method === "POST" && action === "leave") {
        const body = (await request.json().catch(() => null)) as {
          actorId?: string;
          actorName?: string;
        } | null;
        if (!body || !body.actorId) {
          return jsonResponse({ ok: false, error: "Payload de salida inválido." }, 400);
        }
        return stub.leaveRoom(body.actorId, body.actorName || "Usuario");
      }
      if (request.method === "POST" && action === "sync") {
        const body = (await request.json().catch(() => null)) as {
          actorId?: string;
          actorName?: string;
          actorRole?: string;
          isJoin?: boolean;
          snapshot?: WorkspaceSnapshot;
        } | null;
        if (!body || !body.actorId || !body.snapshot) {
          return jsonResponse({ ok: false, error: "Payload de sincronización inválido." }, 400);
        }
        return stub.syncSnapshot(
          body.actorId,
          body.actorName || "Usuario",
          body.actorRole || "VIEWER",
          Boolean(body.isJoin),
          body.snapshot
        );
      }
    }

    return jsonResponse({ ok: false, error: "Ruta no encontrada." }, 404);
  },
};

export class WorkspaceHub extends DurableObject<Env> {
  private readonly STORAGE_KEY = "room_state_v1";

  async createOrRefreshInvite(
    code: string,
    assignedRole: "ADMIN" | "EDITOR" | "VIEWER",
    hostUserId: string,
    hostDisplayName: string,
    incomingSnapshot: WorkspaceSnapshot,
    origin: string
  ): Promise<Response> {
    const now = Date.now();
    const existing = await this.ctx.storage.get<RoomState>(this.STORAGE_KEY);
    const mergedSnapshot = existing
      ? mergeSnapshots(existing.snapshot, incomingSnapshot, hostUserId, "ADMIN", false)
      : incomingSnapshot;

    mergedSnapshot.workspace.isShared = true;
    mergedSnapshot.workspace.inviteCode = code;
    mergedSnapshot.exportedAtMillis = now;

    const invite: StoredInvite = {
      code,
      workspaceId: mergedSnapshot.workspace.id,
      workspaceName: mergedSnapshot.workspace.name,
      currency: mergedSnapshot.workspace.currency,
      assignedRole,
      hostUserId,
      hostDisplayName,
      createdAtMillis: existing?.invite.createdAtMillis ?? now,
      expiresAtMillis: now + 7 * 24 * 60 * 60 * 1000, // 7 días
    };

    const nextState: RoomState = {
      code,
      revision: (existing?.revision ?? 0) + 1,
      invite,
      snapshot: mergedSnapshot,
      updatedAtMillis: now,
    };

    await this.ctx.storage.put(this.STORAGE_KEY, nextState);

    return jsonResponse({
      ok: true,
      code,
      assignedRole,
      joinUrl: `${origin}/join/${code}`,
      deepLink: `financeapp://join/${code}`,
      expiresAtMillis: invite.expiresAtMillis,
      revision: nextState.revision,
    });
  }

  async getInvite(): Promise<Response> {
    const state = await this.ctx.storage.get<RoomState>(this.STORAGE_KEY);
    if (!state) {
      return jsonResponse({ ok: false, error: "Invitación no encontrada o expirada." }, 404);
    }
    if (Date.now() > state.invite.expiresAtMillis) {
      return jsonResponse({ ok: false, error: "El enlace de invitación ha expirado." }, 410);
    }
    return jsonResponse({
      ok: true,
      invite: state.invite,
      revision: state.revision,
      snapshot: state.snapshot,
    });
  }

  async getState(): Promise<Response> {
    const state = await this.ctx.storage.get<RoomState>(this.STORAGE_KEY);
    if (!state) {
      return jsonResponse({ ok: false, error: "Espacio compartido no encontrado." }, 404);
    }
    return jsonResponse({
      ok: true,
      code: state.code,
      revision: state.revision,
      updatedAtMillis: state.updatedAtMillis,
      snapshot: state.snapshot,
    });
  }

  async leaveRoom(actorId: string, actorName: string): Promise<Response> {
    const now = Date.now();
    const state = await this.ctx.storage.get<RoomState>(this.STORAGE_KEY);
    if (!state) {
      return jsonResponse({ ok: false, error: "Espacio compartido no encontrado." }, 404);
    }

    const leavingMember = state.snapshot.members.find((m) => m.userId === actorId);
    const displayName = leavingMember?.displayName || actorName || "Usuario";
    const remainingMembers = state.snapshot.members.filter((m) => m.userId !== actorId);
    const removedSet = new Set<string>(state.snapshot.removedMemberIds || []);
    removedSet.add(actorId);

    const leaveLog = {
      id: crypto.randomUUID(),
      workspaceId: state.snapshot.workspace.id,
      actorId,
      actorName: displayName,
      entityType: "member",
      entityId: actorId,
      action: "left",
      summary: `${displayName} salió del espacio`,
      createdAtMillis: now,
    };

    const updatedLogs = [leaveLog, ...(state.snapshot.activityLogs || [])].slice(0, 100);
    const nextSnapshot: WorkspaceSnapshot = {
      ...state.snapshot,
      exportedAtMillis: now,
      members: remainingMembers,
      removedMemberIds: Array.from(removedSet),
      activityLogs: updatedLogs,
    };

    const nextState: RoomState = {
      ...state,
      revision: state.revision + 1,
      snapshot: nextSnapshot,
      updatedAtMillis: now,
    };

    await this.ctx.storage.put(this.STORAGE_KEY, nextState);

    return jsonResponse({
      ok: true,
      code: nextState.code,
      revision: nextState.revision,
      updatedAtMillis: nextState.updatedAtMillis,
      snapshot: nextState.snapshot,
    });
  }

  async syncSnapshot(
    actorId: string,
    actorName: string,
    actorRole: string,
    isJoin: boolean,
    incomingSnapshot: WorkspaceSnapshot
  ): Promise<Response> {
    const now = Date.now();
    const state = await this.ctx.storage.get<RoomState>(this.STORAGE_KEY);
    if (!state) {
      return jsonResponse({ ok: false, error: "Espacio compartido no encontrado." }, 404);
    }

    // Si el usuario fue eliminado o salió del espacio y no se está uniendo explícitamente, no puede reactivarse ni sobrescribir
    const existingRemoved = new Set<string>(state.snapshot.removedMemberIds || []);
    if (!isJoin && existingRemoved.has(actorId)) {
      return jsonResponse({
        ok: true,
        code: state.code,
        revision: state.revision,
        updatedAtMillis: state.updatedAtMillis,
        snapshot: state.snapshot,
      });
    }

    const memberRecord = state.snapshot.members.find((m) => m.userId === actorId);
    const effectiveRole = memberRecord?.role || actorRole;

    // Lector solo consulta (pull), salvo si se está uniendo por primera vez o actualizando su propio perfil
    if (effectiveRole === "VIEWER" && !isJoin) {
      const incomingSelf = incomingSnapshot.members.find((m) => m.userId === actorId);
      if (
        memberRecord &&
        incomingSelf &&
        (memberRecord.displayName !== incomingSelf.displayName ||
          (memberRecord.avatarIconKey || "person") !== (incomingSelf.avatarIconKey || "person"))
      ) {
        memberRecord.displayName = incomingSelf.displayName;
        memberRecord.avatarIconKey = incomingSelf.avatarIconKey || "person";
        const updatedState: RoomState = {
          ...state,
          revision: state.revision + 1,
          updatedAtMillis: now,
        };
        await this.ctx.storage.put(this.STORAGE_KEY, updatedState);
        return jsonResponse({
          ok: true,
          code: updatedState.code,
          revision: updatedState.revision,
          updatedAtMillis: updatedState.updatedAtMillis,
          snapshot: updatedState.snapshot,
        });
      }
      return jsonResponse({
        ok: true,
        code: state.code,
        revision: state.revision,
        updatedAtMillis: state.updatedAtMillis,
        snapshot: state.snapshot,
      });
    }

    const merged = mergeSnapshots(state.snapshot, incomingSnapshot, actorId, effectiveRole, isJoin);
    const removedSet = new Set(merged.removedMemberIds || []);
    const incomingSelf = incomingSnapshot.members.find((m) => m.userId === actorId);

    // Asegurar que el actor figure en la lista de miembros si no fue eliminado (o si se está uniendo explícitamente)
    if (!removedSet.has(actorId) && !merged.members.some((m) => m.userId === actorId)) {
      merged.members.push({
        workspaceId: merged.workspace.id,
        userId: actorId,
        displayName: incomingSelf?.displayName || actorName,
        role: effectiveRole,
        joinedAtMillis: now,
        avatarIconKey: incomingSelf?.avatarIconKey || "person",
      });
    }
    merged.exportedAtMillis = now;

    const nextState: RoomState = {
      ...state,
      revision: state.revision + 1,
      snapshot: merged,
      updatedAtMillis: now,
    };

    await this.ctx.storage.put(this.STORAGE_KEY, nextState);

    return jsonResponse({
      ok: true,
      code: nextState.code,
      revision: nextState.revision,
      updatedAtMillis: nextState.updatedAtMillis,
      snapshot: nextState.snapshot,
    });
  }
}

function mergeByIdWithTimestamp<T extends { id: string; updatedAtMillis?: number; createdAtMillis?: number }>(
  base: T[],
  incoming: T[]
): T[] {
  const map = new Map<string, T>();
  for (const item of base) map.set(item.id, item);
  for (const item of incoming) {
    const prev = map.get(item.id);
    if (!prev) {
      map.set(item.id, item);
    } else {
      const prevTs = prev.updatedAtMillis ?? prev.createdAtMillis ?? 0;
      const nextTs = item.updatedAtMillis ?? item.createdAtMillis ?? 0;
      if (nextTs >= prevTs) {
        map.set(item.id, item);
      }
    }
  }
  return Array.from(map.values());
}

function mergeSnapshots(
  base: WorkspaceSnapshot,
  incoming: WorkspaceSnapshot,
  actorId: string,
  actorRole: string,
  isJoin: boolean
): WorkspaceSnapshot {
  const isAdmin = actorRole === "ADMIN";

  const workspace =
    isAdmin && incoming.workspace.updatedAtMillis >= base.workspace.updatedAtMillis
      ? { ...incoming.workspace, isShared: true, inviteCode: base.workspace.inviteCode ?? incoming.workspace.inviteCode }
      : base.workspace;

  // Tombstones de miembros eliminados: solo un Admin puede agregar eliminaciones;
  // si un usuario se une explícitamente por invitación (isJoin), se reactiva.
  const removedSet = new Set<string>(base.removedMemberIds || []);
  if (isAdmin) {
    for (const removedId of incoming.removedMemberIds || []) {
      if (removedId) removedSet.add(removedId);
    }
    // También respetar logs recientes de eliminación de miembro si el miembro ya no viene en incoming
    const incomingMemberIds = new Set(incoming.members.map((m) => m.userId));
    for (const log of incoming.activityLogs || []) {
      const entityType = String((log as Record<string, unknown>).entityType || "");
      const action = String((log as Record<string, unknown>).action || "");
      const entityId = String((log as Record<string, unknown>).entityId || "");
      if (entityType === "member" && action === "removed" && entityId && !incomingMemberIds.has(entityId)) {
        removedSet.add(entityId);
      }
    }
  }
  if (isJoin && actorId) {
    removedSet.delete(actorId);
  }

  // Miembros:
  // - Cada usuario es dueño de su propio displayName y avatarIconKey.
  // - Solo Admin puede cambiar roles o eliminar miembros.
  const memberMap = new Map(
    base.members
      .filter((m) => !removedSet.has(m.userId))
      .map((m) => [m.userId, { ...m }])
  );
  for (const m of incoming.members) {
    if (removedSet.has(m.userId)) continue;
    const prev = memberMap.get(m.userId);
    if (!prev) {
      memberMap.set(m.userId, { ...m });
    } else {
      const isSelf = m.userId === actorId;
      memberMap.set(m.userId, {
        ...prev,
        displayName: isSelf ? m.displayName : prev.displayName,
        avatarIconKey: isSelf ? (m.avatarIconKey || prev.avatarIconKey || "person") : (prev.avatarIconKey || m.avatarIconKey || "person"),
        role: isAdmin ? m.role : prev.role,
      });
    }
  }

  // Categorías y métodos: Admin prevalece; otros solo ven los existentes
  const categories = isAdmin
    ? mergeByIdWithTimestamp(base.categories, incoming.categories)
    : base.categories;
  const paymentMethods = isAdmin
    ? mergeByIdWithTimestamp(base.paymentMethods, incoming.paymentMethods)
    : base.paymentMethods;

  // Transacciones: si es Editor, cualquier nueva transacción se fuerza a PENDING_APPROVAL y no puede auto-aprobar
  const sanitizedIncomingTx = isAdmin
    ? incoming.transactions
    : incoming.transactions.map((tx) => {
        const prev = base.transactions.find((b) => b.id === tx.id);
        if (prev && prev.approvalStatus === "APPROVED") return prev;
        return { ...tx, approvalStatus: tx.approvalStatus === "APPROVED" ? "PENDING_APPROVAL" : tx.approvalStatus };
      });
  const transactions = mergeByIdWithTimestamp(base.transactions, sanitizedIncomingTx);

  const recurringTemplates = isAdmin
    ? mergeByIdWithTimestamp(base.recurringTemplates, incoming.recurringTemplates)
    : base.recurringTemplates;

  const recurringOccurrences = mergeByIdWithTimestamp(
    base.recurringOccurrences,
    incoming.recurringOccurrences
  );

  const sanitizedIncomingPayments = isAdmin
    ? incoming.occurrencePayments
    : incoming.occurrencePayments.map((p) => {
        const prev = base.occurrencePayments.find((b) => b.id === p.id);
        if (prev && prev.approvalStatus === "APPROVED") return prev;
        return { ...p, approvalStatus: p.approvalStatus === "APPROVED" ? "PENDING_APPROVAL" : p.approvalStatus };
      });
  const occurrencePayments = mergeByIdWithTimestamp(
    base.occurrencePayments,
    sanitizedIncomingPayments
  );

  const activityLogs = mergeByIdWithTimestamp(base.activityLogs, incoming.activityLogs)
    .sort((a, b) => (b.createdAtMillis ?? 0) - (a.createdAtMillis ?? 0))
    .slice(0, 100);

  return {
    version: Math.max(base.version, incoming.version),
    exportedAtMillis: Math.max(base.exportedAtMillis, incoming.exportedAtMillis),
    workspace,
    members: Array.from(memberMap.values()),
    removedMemberIds: Array.from(removedSet),
    categories,
    paymentMethods,
    transactions,
    recurringTemplates,
    recurringOccurrences,
    occurrencePayments,
    activityLogs,
  };
}
