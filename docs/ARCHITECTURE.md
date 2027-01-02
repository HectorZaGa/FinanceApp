# FinanceApp — Arquitectura Técnica (v1.1.2)

## 1. Visión general
**FinanceApp** es una aplicación Android nativa (**Kotlin + Jetpack Compose + Material 3**, `minSdk 26`, `compileSdk 35`, `targetSdk 35`) para gestión financiera personal y compartida bajo licencia **GPL-3.0**. Opera con arquitectura **local-first** sobre **Room (SQLite)** y sincronización remota opcional entre dispositivos mediante un **Cloudflare Worker** con Durable Object SQLite (`https://finance.hectorzaga96.workers.dev`).

---

## 2. Módulos Gradle y Backend

| Módulo / Carpeta | Responsabilidad principal |
| :--- | :--- |
| **`:core-domain`** | Modelos serializables (`FinanceModels.kt`, `SyncModels.kt`), importes exactos en centavos (`Long`), roles y aprobaciones, reglas de negocio (`FinanceRules`), recurrencias (`RecurringScheduler`), analítica (`FinanceAnalytics`), parser heurístico de comprobantes (`ReceiptParser`), exportador CSV (`CsvExporter`) e interfaz `FinanceRepository`. |
| **`:core-ui`** | Sistema de diseño (Oscuro `#121212`, OLED puro `#000000`, Claro `#F8F9FA`, color de acento dinámico/personalizado con contraste adaptativo WCAG en `AccentContrastUtils`), barra inferior deslizante (`FinanceSlidingNavigationBar`), selector de idioma (`AppLocaleHelper`, `LanguageBottomSheet`), selector de color y diálogos de período/día. |
| **`:core-data`** | Base de datos Room (`FinanceDatabase` **v5** con migraciones `1→2→3→4→5`), DAOs reactivos (`FinanceDao`), preferencias locales e identidad determinista del dispositivo (`LocalPreferencesStore`), repositorio transaccional (`LocalFinanceRepository`) y cliente HTTP (`WorkerSyncClient`). |
| **`:app`** | `MainActivity` con `HorizontalPager` de 5 pestañas (*Estadíst.*, *Fijos*, *Resumen*, *Movim.*, *Espacios*), `FinanceAppViewModel`, borradores de formularios (`FormDrafts`), escaneo OCR y QR de comprobantes (`ReceiptOcrHelper`, `ReceiptQrHelper`, `QrCodeUtils`), recordatorios con `WorkManager` (`RecurringReminderWorker`) y actualizador OTA (`AppUpdateManager`, `UpdateDialogs`). |
| **`worker/`** | Cloudflare Worker (`name = "finance"`, TypeScript) con Durable Object `WorkspaceHub` (SQLite) para enlaces cortos `/join/<code>`, invitaciones con rol asignado (TTL 7 días), fusión de snapshots con control de permisos, tombstones de miembros y salida definitiva por UID. |

---

## 3. Reglas financieras y persistencia local

* **Precisión exacta en centavos:** Todos los montos (`amountCents`, `expectedAmountCents`, `paidAmountCents`, `lateFeeCents`) se almacenan como `Long` en centavos para evitar errores de punto flotante.
* **Moneda fija por espacio:** Cada espacio financiero define una moneda inmutable (`PEN`, `USD`, `EUR`, `MXN`, `COP`, `CLP`) al crearse.
* **Esquema Room (`FinanceDatabase` v5):**
  * Tablas: `workspaces`, `workspace_members` (incluye `avatarIconKey`), `workspace_periods`, `categories`, `payment_methods`, `transactions` (incluye `isBilled`), `recurring_templates` (incluye `secondDueDayOfMonth` y `lateFeeCents`), `recurring_occurrences`, `occurrence_payments` (incluye `lateFeeCents`) y `activity_logs`.
  * **Operaciones atómicas:** Registro y anulación de pagos de obligaciones, aprobaciones/rechazos, eliminación segura de espacios en orden de claves foráneas y fusión de snapshots se ejecutan dentro de `database.withTransaction`.
* **Inmutabilidad histórica en fijos:** Cada obligación mensual conserva su snapshot (`titleSnapshot`, `expectedAmountCents`, `dueDateEpochDay`, `paidAmountCents`) con índice único `(templateId, periodKey)`. Editar una plantilla solo puede actualizar obligaciones futuras en estado `PENDING` sin pagos.
* **Borradores automáticos (`FormDrafts.kt`):** `TransactionFormSheet` y `RecurringTemplateFormSheet` persisten en `FinanceAppViewModel` los campos escritos si el *bottom sheet* se cierra accidentalmente; al guardar o cerrar vacío, el borrador se limpia automáticamente.

---

## 4. Identidad, roles y sincronización remota

* **Identidad estable por dispositivo (`LocalPreferencesStore`):** El `userId` (UUID) se deriva de forma determinista de `Settings.Secure.ANDROID_ID` (con migración automática de UUIDs aleatorios heredados vía `migrateLocalUserId`) para evitar perfiles duplicados al reinstalar o restaurar respaldos. El nombre inicial toma el nombre del dispositivo como valor por defecto.
* **Propiedad de perfil y protección contra suplantación:**
  * El actor activo (`activeMember`) se resuelve estrictamente por el `userId` local; no existe cambio manual de identidad entre miembros.
  * Cada usuario es el único dueño de su `displayName` y `avatarIconKey`. Al actualizarlos en **Configuración → Perfil y respaldo**, se propagan a sus movimientos y se sincronizan automáticamente con todas las salas vinculadas (`syncAllLinkedWorkspaces`).
* **Roles y permisos (reforzados en app y Worker):**
  * `ADMIN`: Control total; sus movimientos nacen `APPROVED`; puede aprobar/rechazar registros de editores, gestionar categorías, métodos de pago, plantillas, roles y bajas de miembros.
  * `EDITOR`: Sus movimientos y pagos nacen `PENDING_APPROVAL` y no suman en Resumen ni Estadísticas hasta aprobación de un `ADMIN`. El Worker impide auto-aprobación o sobrescritura de registros aprobados.
  * `VIEWER` (Lector): Solo consulta (pull); únicamente puede actualizar su propio `displayName`/`avatarIconKey` o unirse por invitación.
* **Endpoints del Cloudflare Worker (`worker/src/index.ts`):**
  * `GET /health`: Verificación de disponibilidad.
  * `GET /join/:code`: Página HTML con Deep Link `financeapp://join/:code`.
  * `POST /api/invites` y `GET /api/invites/:code`: Creación y resolución de invitaciones con rol y snapshot.
  * `GET /api/rooms/:code/state` y `POST /api/rooms/:code/sync`: Polling en primer plano (`startForegroundAutoSyncLoop`) y fusión de snapshots con `removedMemberIds` (tombstones).
  * `POST /api/rooms/:code/leave`: Salida definitiva por UID; elimina al usuario para todos los participantes y bloquea su reactivación salvo nueva unión explícita (`isJoin = true`).

---

## 5. Respaldos locales (JSON)

En **Configuración → Perfil y respaldo** se ofrecen dos formatos independientes (con autodetección al importar):
1. **Respaldo de espacio activo (`WorkspaceSnapshot` v2):** Exporta/importa únicamente los datos del espacio activo (movimientos, períodos, categorías, métodos, fijos, pagos y registros) sin alterar el perfil ni las preferencias locales.
2. **Respaldo de cuenta completa (`AccountBackupSnapshot` v1):** Exporta/importa el perfil (`LocalUserProfile`), tema (`AppThemePreferences`), reglas de notificaciones (`NotificationPreferences`), URL del Worker y todos los espacios, remapeando el `userId` anterior al UUID estable del dispositivo actual para evitar duplicados.

---

## 6. Escaneo de comprobantes (OCR y QR) y Notificaciones

* **OCR unbundled (`ReceiptOcrHelper.kt` + `ReceiptParser.kt`):** Usa `com.google.android.gms:play-services-mlkit-text-recognition` (modelo gestionado por Google Play Services para mantener el APK en ~2.8 MB) y heurística de extracción de montos, comercio e ítems desde cámara o galería.
* **Escaneo QR (`ReceiptQrHelper.kt` + `QrCodeUtils.kt`):** Lectura de QR de comprobantes (formato SUNAT CPE y texto libre) mediante **ZXing** / `play-services-code-scanner`, y generación de QR para invitaciones remotas.
* **Recordatorios personalizables (`RecurringReminderWorker.kt` + `NotificationsSettingsView.kt`):**
  * Reglas independientes (`ReminderRule`) para gastos fijos e ingresos fijos con anticipación configurable (mismo día, 1/2/5 días, 1 semana, 15/30 días o personalizado) y hora exacta (`hour`, `minute`).
  * Interruptor opcional **`ringAlarm`** por aviso: despacha por un canal de alta prioridad (`finance_recurring_alarms`) con sonido de alarma y vibración, separado del canal estándar (`finance_recurring_reminders`).
  * Verificación periódica cada 15 minutos con `WorkManager` y deduplicación diaria por ocurrencia y regla.

---

## 7. UI/UX, Actualizaciones OTA y CI/CD

* **Adaptación visual y accesibilidad:** `fontScale` acotado (`0.85f..1.20f`) en `LocalDensity`, `ModalBottomSheet` a ancho completo para formularios/invitaciones/avisos, tinte dinámico de las barras del sistema Android (`applySystemBarStyles` acorde a `surfaceCard`/`canvas` y tema claro/oscuro), ripples ajustados a contenedores cuadrados redondeados (`Surface`), barras de progreso limpias (`gapSize = 0.dp`, `drawStopIndicator = {}`) e íconos de categoría seleccionados con `FinanceTheme.colors.onAccent`.
* **Actualizador OTA (`AppUpdateManager.kt` + `UpdateDialogs.kt`):** Consulta GitHub Releases mediante el ID numérico inmutable del repositorio (`1518331920L`), compara SemVer, selecciona automáticamente el APK del ABI compatible (`arm64-v8a`, `armeabi-v7a`, `x86_64` o universal) y gestiona la descarga e instalación vía `FileProvider` (`cache-path: updates/`).
* **Flujo Git y Releases (`.github/workflows/release.yml`):**
  * Exclusión local del hook global (`core.hooksPath = .githooks`, `.githooks/post-commit`).
  * Pipeline centralizado en **`Frankie-Devs/workflows/.github/workflows/android-release.yml@main`**: al hacer merge a `main` calcula SemVer por *Conventional Commits*, compila APKs release firmados con `ANDROID_KEYSTORE_*`, genera `SHA256SUMS.txt`, crea el tag `vX.Y.Z`, publica el Release y sincroniza `version.properties` de vuelta en `develop`.
