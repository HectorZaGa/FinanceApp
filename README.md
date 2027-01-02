<div align="center">

<br/>

<img src="assets/logo.svg" alt="FinanceApp app icon" width="168" />

# FinanceApp

### Gestión Financiera Personal y Compartida para Android

<br/>

[![Release](https://img.shields.io/github/v/release/HectorZaGa/FinanceApp?style=for-the-badge&label=Versi%C3%B3n&color=3B82F6&labelColor=0d1117)](https://github.com/HectorZaGa/FinanceApp/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/HectorZaGa/FinanceApp/release.yml?branch=main&style=for-the-badge&label=Release%20APK&labelColor=0d1117)](https://github.com/HectorZaGa/FinanceApp/actions/workflows/release.yml)
[![Descargas](https://img.shields.io/github/downloads/HectorZaGa/FinanceApp/total?style=for-the-badge&label=Descargas&color=1D4ED8&labelColor=0d1117)](https://github.com/HectorZaGa/FinanceApp/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117)](https://github.com/HectorZaGa/FinanceApp/releases/latest)
[![Licencia](https://img.shields.io/badge/Licencia-GPL--3.0-blue?style=for-the-badge&labelColor=0d1117)](LICENSE)

<br/>

[**Características**](#caracteristicas) · [**Descarga**](#descarga) · [**Compilación**](#compilacion) · [**Releases**](#releases) · [**Licencia**](#licencia)

<br/>

</div>

> [!NOTE]
> FinanceApp funciona con arquitectura **local-first (Room SQLite)** y cálculos exactos en centavos. La vinculación entre dispositivos es opcional y se realiza mediante **Cloudflare Worker + Durable Objects**.

---

<div align="center">

<h1><a id="caracteristicas"></a>Características</h1>

<table>
  <tr>
    <td width="50%" valign="top">

#### Panel, Movimientos y Escaneo QR
- **Dashboard en tiempo real:** KPIs del mes (*Ingresos*, *Gastos pagados*, *Balance neto*, *Pendientes*, *Vencidos* y *Recurrentes*), evolución de 6 meses, distribución por categorías y actividad reciente con filtros dinámicos.
- **Control por roles y aprobaciones:** Registro rápido de ingresos y gastos con rol `Admin`, `Editor` y `Lector`. Los registros enviados por editores quedan en `Pendiente` hasta ser aprobados por un administrador.
- **Escaneo de comprobantes QR:** Lectura de códigos QR de boletas y facturas mediante **ZXing** y reconocimiento de texto con **ML Kit** directo desde el formulario de movimientos.
- **Avisos con alarmas opcionales:** Editor en *bottom sheet* para recordatorios de vencimientos con notificación y alarma sonora configurable.

#### Gastos Fijos y Reportes
- **Plantillas recurrentes flexibles:** Frecuencias semanal, quincenal, mensual, bimestral, trimestral, semestral, anual o personalizada con generación idempotente de obligaciones.
- **Pagos completos, parciales y sobrepagos:** Control detallado de saldos, anulación segura y edición de plantillas sin alterar el historial previo.
- **Estadísticas y exportación CSV:** Análisis por mes, trimestre, semestre, año o rango personalizado, comparativa contra período anterior, porcentaje de ahorro y exportación **CSV** compatible con Excel.

    </td>
    <td width="50%" valign="top">

#### Espacios Compartidos y Sincronización
- **Múltiples espacios con moneda fija:** Separa finanzas personales, pareja o proyectos con administración independiente de miembros y permisos.
- **Invitación por QR y Deep Links:** Comparte enlaces remotos (`financeapp://join/<código>` y `https://finance.hectorzaga96.workers.dev/join/<código>`) o escanea el QR desde otro teléfono.
- **Sincronización en tiempo real:** Identidad estable por UUID de dispositivo, perfil sincronizado con ícono, protección contra suplantación de rol, salida real por UID y sincronización automática al volver a primer plano.

#### Diseño, Respaldo y Actualizaciones OTA
- **Tema Oscuro, OLED puro y Claro:** Interfaz nativa en **Kotlin + Jetpack Compose + Material 3** con barra inferior deslizante y barras del sistema adaptadas al tema.
- **Respaldo y restauración en JSON:** Exportación e importación separada de respaldos locales sin depender de cuentas en la nube.
- **Actualizaciones OTA vía GitHub Releases:** Verifica, descarga e instala automáticamente el APK compatible con el ABI del dispositivo usando el ID inmutable (`1518331920`).

    </td>
  </tr>
</table>

</div>

---

<div align="center">

<h1><a id="descarga"></a>Descarga</h1>

<a href="https://github.com/HectorZaGa/FinanceApp/releases/latest" target="_blank" rel="noopener noreferrer"><img src="https://cdn.jsdelivr.net/gh/JMcrafter26/badges@main/src/assets/supported/android/cozy.svg" alt="Disponible en Android" height="56" /></a>

<br/>

Descarga el último APK firmado (`arm64-v8a`, `armeabi-v7a`, `x86_64` o universal) desde la página de [Releases](https://github.com/HectorZaGa/FinanceApp/releases/latest).

Para la instalación manual (*sideload*) o actualizaciones OTA, habilita **"Instalar aplicaciones desconocidas"** en Android cuando el sistema lo solicite.

</div>

---

<div align="center">

<h1><a id="compilacion"></a>Compilación</h1>

</div>

### Requisitos

- **JDK 21** (Gradle 8.10.2 · Kotlin + Jetpack Compose + Material 3; no compatible con JDK 25)
- **Android SDK** (`compileSdk 35`, `minSdk 26`, `targetSdk 35`)
- **Node.js + Wrangler** *(solo si despliegas el Cloudflare Worker en `worker/`)*

### Comandos

```powershell
# Apuntar JAVA_HOME a JDK 21 si el global usa otra versión
$env:JAVA_HOME = "C:\ruta\a\tu\jdk-21"

# Pruebas unitarias (dominio + datos)
.\gradlew.bat :core-domain:test :core-data:testDebugUnitTest --no-daemon

# Compilar APK Debug y Release (splits ABI + universal)
.\gradlew.bat :app:assembleDebug :app:assembleRelease --no-daemon
```

### Cloudflare Worker (`worker/`)

```powershell
cd worker
npm install
wrangler whoami
npm run deploy
```

---

<div align="center">

<h1><a id="releases"></a>Releases y Firma</h1>

</div>

- Este repositorio está excluido del hook global (`core.hooksPath = .githooks`).
- El versionado SemVer (`version.properties`), los tags `vX.Y.Z`, las notas limpias de actualización, los APKs con `SHA256SUMS.txt` y la publicación de GitHub Releases se gestionan automáticamente en [`.github/workflows/release.yml`](.github/workflows/release.yml) mediante `Frankie-Devs/workflows` (pipeline de 4 etapas con respaldo local) al hacer merge en `main`.
- La firma fija de Release usa `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` y `ANDROID_KEY_PASSWORD` en GitHub Secrets (o `keystore.properties` en local).

---

<div align="center">

<h1><a id="licencia"></a>Licencia</h1>

</div>

Copyright © 2027 **HectorZaGa**.

Este proyecto se distribuye bajo la licencia **GNU General Public License v3.0 (GPL-3.0)**. Consulta el archivo [`LICENSE`](LICENSE) para los términos completos y [`NOTICE`](NOTICE) para las atribuciones de librerías de terceros.
