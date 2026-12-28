# FinanceApp — Arquitectura Técnica (Android Local-First)

## 1. Visión general
Aplicación Android nativa (Kotlin + Jetpack Compose) para gestión financiera individual y compartida, inspirada en el sistema visual y de navegación de `nfc-bridge-android`.

## 2. Módulos Gradle
- **`:core-domain`**: Modelos de negocio, precisión decimal en centavos (`Long`), roles (`ADMIN`, `EDITOR`, `VIEWER`), flujo de aprobación (`APPROVED`, `PENDING_APPROVAL`, `REJECTED`), reglas de recurrencia e interfaces de repositorio.
- **`:core-ui`**: Sistema de diseño portado de `nfc-bridge-android` (Dark `#121212`, OLED `#000000`, Light `#F8F9FA`, Electric Blue `#3B82F6`, semáforo Verde/Ámbar/Rojo, contraste adaptativo WCAG) y barra de navegación deslizante inferior.
- **`:core-data`**: Base de datos Room (SQLite) local-first, DAOs reactivos (`Flow`), preferencias locales y repositorio desacoplado para enchufar sincronización remota vía Cloudflare Worker (Durable Objects) en la Fase 6.
- **`:app`**: `MainActivity`, navegación de 5 pestañas (`HorizontalPager` + Bottom Bar), selector de espacios, pantallas de módulos y configuración.

## 3. Reglas financieras clave
- **Importes exactos:** Almacenados en centavos (`amountCents: Long`, `> 0`) para evitar errores de punto flotante.
- **Moneda fija por espacio:** Cada espacio financiero define su moneda base (ej. `PEN`, `USD`, `EUR`, `MXN`, `COP`, `CLP`) al crearse.
- **Roles y aprobaciones:**
  - `ADMIN`: Control total; sus movimientos y pagos se guardan como `APPROVED` y puede aprobar/rechazar registros de editores.
  - `EDITOR`: Puede registrar movimientos y pagos, que nacen en `PENDING_APPROVAL` hasta que un `ADMIN` los apruebe. No suman en Dashboard/Estadísticas hasta ser aprobados.
  - `VIEWER` (Lector): Solo consulta.
- **Gastos recurrentes:** Cada obligación mensual guarda su snapshot independiente (`expectedAmountCents`, `dueDateEpochDay`, `paidAmountCents`) con clave única `(templateId, periodKey)`. Editar la plantilla nunca altera obligaciones históricas.
