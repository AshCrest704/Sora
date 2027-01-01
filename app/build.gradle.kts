import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// ---------------------------------------------------------------------------
// 版本号唯一来源：根目录 version.properties
//   VERSION_NAME=1.0.0
//   VERSION_CODE=1
// 构建只读取，不自动递增；递增由 `bumpVersionCode` 任务在提交前完成。
// ---------------------------------------------------------------------------
val versionPropsFile = rootProject.file("version.properties")
val versionProps: Properties = Properties().apply {
    if (versionPropsFile.exists()) versionPropsFile.inputStream().use { load(it) }
}
val soraVersionName: String = versionProps.getProperty("VERSION_NAME")?.trim().orEmpty()
val soraVersionCode: Int = versionProps.getProperty("VERSION_CODE")?.trim()?.toIntOrNull() ?: 0

require(soraVersionName.isNotBlank()) { "version.properties 缺少 VERSION_NAME" }
require(soraVersionCode > 0) { "version.properties 的 VERSION_CODE 必须是正整数" }

// ---------------------------------------------------------------------------
// Release 签名：只从环境变量或仓库外的本机文件读取，绝不写进仓库。
// 查找顺序：
//   1. 环境变量 SORA_SIGNING_FILE 指向的 properties 文件（CI / 自定义本机配置）
//   2. 仓库根目录 keystore.properties（已 gitignore）
//   3. D:/Android/Key/keystore.properties（维护机共用 AshCrest 正式密钥）
// 单项值仍可由 SORA_KEYSTORE_PATH / SORA_KEY_ALIAS / SORA_STORE_PASSWORD / SORA_KEY_PASSWORD 覆盖。
// Release 构建缺少签名时会明确失败，绝不回退到 Debug 签名或生成临时密钥。
// ---------------------------------------------------------------------------
val signingFileCandidates = listOfNotNull(
    System.getenv("SORA_SIGNING_FILE")?.takeIf { it.isNotBlank() }?.let(::File),
    rootProject.file("keystore.properties"),
    File("D:/Android/Key/keystore.properties"),
)
val localSigningFile: File? = signingFileCandidates.firstOrNull { it.exists() }
val localSigningProps: Properties = Properties().apply {
    localSigningFile?.inputStream()?.use { load(it) }
}
fun signingValue(env: String, prop: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: localSigningProps.getProperty(prop)?.takeIf { it.isNotBlank() }

val releaseStoreFile: File? = signingValue("SORA_KEYSTORE_PATH", "storeFile")
    ?.let { File(it) }
    ?.takeIf { it.exists() }
val releaseStorePassword: String? = signingValue("SORA_STORE_PASSWORD", "storePassword")
val releaseKeyAlias: String? = signingValue("SORA_KEY_ALIAS", "keyAlias")
val releaseKeyPassword: String? = signingValue("SORA_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning: Boolean =
    releaseStoreFile != null && releaseStorePassword != null && releaseKeyAlias != null && releaseKeyPassword != null

val skipApkExport: Boolean = providers.gradleProperty("soraSkipApkExport").orNull.toBoolean() ||
    System.getenv("CI").toBoolean()

android {
    namespace = "com.ashcrest.sora"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.ashcrest.sora"
        minSdk = 33
        targetSdk = 37
        versionCode = soraVersionCode
        versionName = soraVersionName

        // 只保留 arm64-v8a：项目仅面向现代 64 位 ARM 设备，移除其余 ABI 以减小 APK。
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isDebuggable = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)

    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.squircle)
    implementation(libs.miuix.material)
    implementation(libs.miuix.nav)
    implementation(libs.hiddenapibypass)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

// ---------------------------------------------------------------------------
// 版本递增：只在提交前手动/由 pre-commit hook 调用，构建任务不自动调用。
// ---------------------------------------------------------------------------
tasks.register("bumpVersionCode") {
    group = "versioning"
    description = "将 version.properties 的 VERSION_CODE 加 1（提交前执行）"
    doLast {
        val current = versionProps.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
            ?: error("version.properties 缺少合法的 VERSION_CODE")
        val next = current + 1
        val text = buildString {
            appendLine("VERSION_NAME=$soraVersionName")
            appendLine("VERSION_CODE=$next")
        }
        versionPropsFile.writeText(text)
        logger.lifecycle("Sora versionCode: $current -> $next (versionName=$soraVersionName)")
    }
}

// ---------------------------------------------------------------------------
// APK 导出：统一命名 Sora-<versionName>(<versionCode>)-<buildType>.apk
// 本地默认输出到 D:/Android/Apk/Sora Apk，可用 SORA_APK_OUTPUT_DIR 覆盖。
// CI 通过 -PsoraApkOutputDir 指向临时目录，再上传 Artifact。
// ---------------------------------------------------------------------------
val apkOutputDir: String = providers.gradleProperty("soraApkOutputDir").orNull
    ?: System.getenv("SORA_APK_OUTPUT_DIR")?.takeIf { it.isNotBlank() }
    ?: "D:/Android/Apk/Sora Apk"

val exportReleaseApk = tasks.register<Copy>("exportReleaseApk") {
    group = "distribution"
    description = "导出已签名的 Sora-${soraVersionName}(${soraVersionCode})-release.apk"
    mustRunAfter("assembleRelease")
    from(layout.buildDirectory.dir("outputs/apk/release")) {
        include("*.apk")
        exclude("*-unsigned.apk")
    }
    into(apkOutputDir)
    rename { "Sora-${soraVersionName}(${soraVersionCode})-release.apk" }

    // 新版本导出后删除本目录中的旧版本 APK，避免本地堆积多个 APK。
    doFirst {
        val outputDir = file(apkOutputDir)
        val targetName = "Sora-$soraVersionName($soraVersionCode)-release.apk"
        outputDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("Sora-") && it.name.endsWith(".apk") && it.name != targetName }
            ?.forEach { stale ->
                logger.lifecycle("删除旧版本 APK: ${stale.name}")
                stale.delete()
            }
    }
}

if (!skipApkExport) {
    tasks.matching { it.name == "assembleRelease" }.configureEach {
        finalizedBy(exportReleaseApk)
    }
}

gradle.taskGraph.whenReady {
    val requestedTasks = allTasks.map { it.name }
    val buildingReleaseApk = requestedTasks.any {
        it == "assembleRelease" || it == "exportReleaseApk" || it == "bundleRelease" || it == "packageRelease"
    }
    if (buildingReleaseApk && !hasReleaseSigning) {
        val searched = signingFileCandidates.joinToString(", ") { it.path }
        throw GradleException(
            "缺少 Sora Release 正式签名配置。请通过 SORA_SIGNING_FILE / SORA_KEYSTORE_PATH " +
                "或本机 keystore.properties 提供 storeFile、storePassword、keyAlias、keyPassword。" +
                "已查找：$searched"
        )
    }

    val buildingDebugApk = requestedTasks.any { it == "assembleDebug" || it == "packageDebug" }
    val isCi = !System.getenv("CI").isNullOrBlank() || !System.getenv("GITHUB_ACTIONS").isNullOrBlank()
    if (buildingDebugApk && !isCi) {
        throw GradleException("本地开发只允许构建 Release APK；Debug APK 仅由 GitHub Actions CI 构建。")
    }
}
