# FinanceApp

Aplicación Android nativa (**Kotlin + Jetpack Compose**) para gestión financiera personal y compartida, construida con enfoque **local-first (Room SQLite)**, sistema de diseño basado en `nfc-bridge-android` (Oscuro, OLED puro y Claro) y vinculación remota entre dispositivos Android mediante **Cloudflare Worker + Durable Objects**.

---

## Características principales

- **Resumen (Dashboard):** KPIs del mes (*Ingresos*, *Gastos pagados*, *Balance neto*, *Gastos pendientes*, *Vencidos* y *Recurrentes del mes*), evolución de 6 meses, distribución por categorías, próximos vencimientos, últimos movimientos y actividad reciente con filtros dinámicos.
- **Movimientos y aprobaciones:** Registro rápido de ingresos y gastos con búsqueda, filtros y ordenamiento. Los usuarios con rol **Editor** envían registros que quedan en `Pendiente` hasta que un **Admin** los aprueba o rechaza; solo los registros aprobados suman a los indicadores.
- **Gastos fijos (Recurrentes):** Plantillas periódicas (semanal, quincenal, mensual, bimestral, trimestral, semestral, anual y personalizada), generación idempotente de obligaciones mensuales, pagos totales, parciales y sobrepagos, anulación segura y edición de plantillas sin alterar el historial.
- **Estadísticas y reportes:** Análisis por mes, trimestre, semestre, año o rango personalizado, porcentaje de ahorro, comparativa vs. período anterior, ranking de categorías y **exportación CSV** compatible con Excel.
- **Espacios compartidos y vinculación remota:** Múltiples espacios con moneda fija, roles (`Admin`, `Editor`, `Lector`), generación de enlace remoto + código QR, escáner QR sin permisos de cámara (`play-services-code-scanner`), Deep Links (`financeapp://join/<código>` y `https://finance.hectorzaga96.workers.dev/join/<código>`), sincronización bajo demanda y respaldo/restauración local en **JSON**.

---

## Estructura del repositorio

```text
FinanceApp/
├── app/            # UI Jetpack Compose, MainActivity (5 tabs), QR, FileProvider
├── core-domain/    # Modelos exactos en centavos, reglas financieras, analytics y CSV
├── core-ui/        # Tema heredado de NFC Bridge (Dark/OLED/Light) y Bottom Bar deslizante
├── core-data/      # Room Database (SQLite), LocalFinanceRepository y WorkerSyncClient
├── worker/         # Cloudflare Worker (TypeScript + Durable Object SQLite)
└── docs/           # Documentación de arquitectura
```

---

## Compilación Android

El proyecto usa Gradle 8.10.2 (compatible con **JDK 17 / JDK 21**; no con JDK 25). Si tu `JAVA_HOME` global apunta a otra versión, define `JAVA_HOME` al JBR 21 de Android Studio antes de compilar:

```powershell
cd E:\Github\Personal\FinanceApp
$env:JAVA_HOME = "C:\Users\hecto\.jdks\jbr-21.0.11"

# Pruebas unitarias (dominio + datos)
.\gradlew.bat :core-domain:test :core-data:testDebugUnitTest --no-daemon

# APK Debug y Release
.\gradlew.bat :app:assembleDebug :app:assembleRelease --no-daemon
```

---

## Despliegue del Cloudflare Worker

El Worker está preconfigurado para publicarse en **`https://finance.hectorzaga96.workers.dev`**:

```powershell
cd E:\Github\Personal\FinanceApp\worker
npm install
wrangler whoami   # Si no tienes sesión: wrangler login
npm run deploy    # Despliega y verifica /health automáticamente
```

Desde la app Android puedes comprobar la conexión en **Configuración → Servidor remoto (Cloudflare Worker) → Probar**.

---

## Versionado, Releases y Actualizaciones (GitHub Actions)

- El repositorio usa `.githooks/post-commit` (`git config --local core.hooksPath .githooks`) para excluirlo del hook global de auto-versionado.
- El versionado SemVer (`version.properties`), los tags `vX.Y.Z`, checksums `SHA256SUMS.txt` y la publicación de APKs se gestionan desde `.github/workflows/release.yml` mediante `Frankie-Development/workflows` (pipeline de 4 etapas con respaldo local) en cada `push` a `main` o vía `workflow_dispatch`.
- **Permisos requeridos en GitHub:** *Settings → Actions → General → Workflow permissions → Read and write permissions*.
- **Secrets opcionales de firma Release:** `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD` (necesarios para actualizaciones OTA sin desinstalar).
- La app incluye actualización automática desde GitHub Releases (`AppUpdateManager.kt`, ID numérico `1518331920`) accesible desde **Configuración → Actualizaciones (GitHub)**.
