import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import java.util.concurrent.TimeUnit

val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val financeVersionName: String = (versionProps.getProperty("VERSION_NAME") ?: "0.1.0").trim()
val financeVersionCode: Int = (versionProps.getProperty("VERSION_CODE") ?: "1").trim().toIntOrNull() ?: 1
val financePreReleaseSuffix: String = (versionProps.getProperty("PRE_RELEASE_SUFFIX") ?: "").trim()

val financeGitSha: String = try {
    val proc = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
        .directory(rootProject.projectDir)
        .redirectErrorStream(true)
        .start()
    proc.waitFor(2, TimeUnit.SECONDS)
    proc.inputStream.bufferedReader().readText().trim()
        .takeIf { it.isNotEmpty() && !it.contains(" ") } ?: "nogit"
} catch (_: Exception) {
    "nogit"
}

val financeBuildTimestamp: String = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(Date())
val customBuildId: String? = (
    providers.gradleProperty("finance.buildId").orNull
        ?: System.getenv("FINANCE_BUILD_ID")
    )?.trim()?.takeIf { it.isNotEmpty() }

val financeBuildId: String = customBuildId ?: "b$financeVersionCode-$financeGitSha-$financeBuildTimestamp"

extra["financeVersionName"] = financeVersionName
extra["financeVersionCode"] = financeVersionCode
extra["financeBuildId"] = financeBuildId
extra["financePreReleaseSuffix"] = financePreReleaseSuffix

val keystoreFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystoreFile.exists()) {
        keystoreFile.inputStream().use { load(it) }
    }
}
val rawStoreFileFromLines: String? = if (keystoreFile.exists()) {
    keystoreFile.readLines(Charsets.UTF_8)
        .firstOrNull { line ->
            val t = line.trimStart()
            !t.startsWith("#") && !t.startsWith("!") && t.substringBefore('=', "").trim() == "storeFile"
        }
        ?.substringAfter('=', "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
} else {
    null
}
val financeKeystoreFile: String? = listOfNotNull(
    System.getenv("ANDROID_KEYSTORE_PATH")?.trim()?.takeIf { it.isNotEmpty() },
    System.getenv("FINANCE_KEYSTORE_PATH")?.trim()?.takeIf { it.isNotEmpty() },
    keystoreProps.getProperty("storeFile")?.trim()?.takeIf { it.isNotEmpty() },
    rawStoreFileFromLines?.replace('\\', '/')?.takeIf { it.isNotEmpty() },
    rawStoreFileFromLines
).firstOrNull { rootProject.file(it).exists() }
val financeKeystorePassword: String? = (
    System.getenv("ANDROID_KEYSTORE_PASSWORD")
        ?: System.getenv("FINANCE_KEYSTORE_PASSWORD")
        ?: keystoreProps.getProperty("storePassword")
    )?.takeIf { it.isNotEmpty() }
val financeKeyAlias: String? = (
    System.getenv("ANDROID_KEY_ALIAS")
        ?: System.getenv("FINANCE_KEY_ALIAS")
        ?: keystoreProps.getProperty("keyAlias")
    )?.trim()?.takeIf { it.isNotEmpty() }
val financeKeyPassword: String? = (
    System.getenv("ANDROID_KEY_PASSWORD")
        ?: System.getenv("FINANCE_KEY_PASSWORD")
        ?: keystoreProps.getProperty("keyPassword")
    )?.takeIf { it.isNotEmpty() }

val financeHasReleaseSigningComputed =
    financeKeystoreFile != null && financeKeystorePassword != null && financeKeyAlias != null && financeKeyPassword != null
if (keystoreFile.exists() && !financeHasReleaseSigningComputed) {
    logger.warn("[FinanceApp] keystore.properties existe pero falta storeFile válido, alias o contraseñas; usando respaldo temporal si aplica.")
}

extra["financeHasReleaseSigning"] = financeHasReleaseSigningComputed
extra["financeKeystoreFile"] = financeKeystoreFile ?: ""
extra["financeKeystorePassword"] = financeKeystorePassword ?: ""
extra["financeKeyAlias"] = financeKeyAlias ?: ""
extra["financeKeyPassword"] = financeKeyPassword ?: ""

extra["formatFinanceApkFileName"] = { appSlug: String, appVersion: String, abi: String?, buildTypeName: String ->
    val suffix = if (buildTypeName == "release") "" else "-$buildTypeName"
    if (abi.isNullOrBlank()) {
        "$appSlug-$appVersion$suffix.apk"
    } else {
        "$appSlug-$appVersion-$abi$suffix.apk"
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
}
