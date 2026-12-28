# FinanceApp — Arquitectura Técnica (Android Local-First + Cloudflare Worker)

## 1. Visión general
Aplicación Android nativa (Kotlin + Jetpack Compose) para gestión financiera individual y compartida, basada en el sistema visual y de navegación inferior de `nfc-bridge-android`, con almacenamiento local en **Room (SQLite)** y vinculación/sincronización remota entre teléfonos Android mediante un **Cloudflare Worker** con Durable Object SQLite (`https://finance.hectorzaga96.workers.dev`).

## 2. Módulos Gradle y Worker
- **`:core-domain`**: Modelos de negocio serializables (`kotlinx.serialization`), precisión decimal exacta en centavos (`Long`), roles (`ADMIN`, `EDITOR`, `VIEWER`), flujo de aprobación (`APPROVED`, `PENDING_APPROVAL`, `REJECTED`), generador de recurrencias (`RecurringScheduler`), motor analítico (`FinanceAnalytics`), exportador CSV (`CsvExporter`) e interfaz `FinanceRepository`.
- **`:core-ui`**: Sistema de diseño portado de `nfc-bridge-android` (Dark `#121212`, OLED `#000000`, Light `#F8F9FA`, Electric Blue `#3B82F6`, semántica Verde/Ámbar/Rojo, contraste adaptativo WCAG) y barra de navegación inferior deslizante (`FinanceSlidingNavigationBar`).
- **`:core-data`**: Base de datos Room (`FinanceDatabase`), DAOs reactivos (`Flow`), `LocalPreferencesStore`, `LocalFinanceRepository` y cliente HTTP `WorkerSyncClient`.
- **`:app`**: `MainActivity` con `HorizontalPager` de 5 pestañas (*Resumen*, *Movim.*, *Fijos*, *Estadíst.*, *Espacios*), selector de espacios, botón de sincronización rápida, Configuración (Categorías, Métodos de pago, Apariencia, Worker y Respaldo JSON), generación/escaneo QR y manejo de Deep Links.
- **`worker/`**: Cloudflare Worker (`name = "finance"`) con Durable Object `WorkspaceHub` (SQLite) para enlaces cortos `/join/<code>`, invitaciones con rol asignado (TTL 7 días) y fusión de snapshots respetando permisos por rol.

## 3. Reglas financieras y de seguridad
- **Importes exactos:** Almacenados en centavos (`amountCents: Long`, `> 0`) para eliminar imprecisiones de punto flotante.
- **Moneda fija por espacio:** Cada espacio define su moneda base (`PEN`, `USD`, `EUR`, `MXN`, `COP`, `CLP`) al crearse.
- **Roles y aprobaciones:**
  - `ADMIN`: Control total; sus movimientos y pagos nacen `APPROVED` y puede aprobar/rechazar registros de editores, gestionar categorías, métodos de pago, plantillas y miembros.
  - `EDITOR`: Puede registrar movimientos y pagos de obligaciones, que nacen en `PENDING_APPROVAL` hasta aprobación de un `ADMIN`. No suman en Dashboard ni Estadísticas hasta ser aprobados. En el Worker también se refuerza que un `EDITOR` nunca pueda auto-aprobar ni sobrescribir registros aprobados.
  - `VIEWER` (Lector): Solo consulta (y solo recibe sincronización *pull* en el Worker).
- **Gastos recurrentes e inmutabilidad histórica:** Cada obligación mensual guarda su snapshot independiente (`titleSnapshot`, `expectedAmountCents`, `dueDateEpochDay`, `paidAmountCents`) con índice único `(templateId, periodKey)`. Editar una plantilla solo puede afectar obligaciones futuras aún en `PENDING` sin pagos.
- **Operaciones atómicas:** Registrar pagos de obligaciones, aprobar/rechazar pagos vinculados, anular pagos y fusionar snapshots se ejecutan dentro de `database.withTransaction` en Room.
