import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.text.SimpleDateFormat
import java.util.Date

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

val appVersion = libs.versions.app.get()

abstract class ExportApk : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val sourceApk: RegularFileProperty

    @get:OutputFile
    abstract val exportedApk: RegularFileProperty

    @TaskAction
    fun export() {
        sourceApk.get().asFile.copyTo(exportedApk.get().asFile, overwrite = true)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

android {
    namespace = "com.example.socketcan"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    ndkVersion = "30.0.16248370"

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = appVersion.replace(".", "").toInt()
        versionName = appVersion
        externalNativeBuild {
            cmake {
                // Build for devices with 16 KB memory pages.
                arguments += listOf("-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
            }
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("../platform.jks")
            keyAlias = "android"
            keyPassword = "android"
            storePassword = "android"
        }

        create("normal") {
            storeFile = file("../app.jks")
            keyAlias = "android"
            keyPassword = "android"
            storePassword = "android"
        }
    }
    flavorDimensions += "version"

    productFlavors {
        create("normal") {
            dimension = "version"
            applicationId = "com.example.socketcan.normal"
            signingConfig = signingConfigs.getByName("normal")
        }
        create("original") {
            dimension = "version"
            applicationId = "com.example.socketcan"
            signingConfig = signingConfigs.getByName("release")
        }
        create("androidSettings") {
            dimension = "version"
            applicationId = "android.test.settings"
            signingConfig = signingConfigs.getByName("release")
        }
    }
    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.kotlin_module",
            )
        }
    }
    // 签名随 flavor 选择，避免默认 debug 签名覆盖产品配置。
    buildTypes {
        debug { signingConfig = null }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    externalNativeBuild {
        cmake {
            path = file("../jni/CMakeLists.txt")
            version = "3.22.1"
        }
    }

}

androidComponents {
    val releaseDirectory = rootProject.layout.buildDirectory.dir("v$appVersion")
    val serverRoot = providers.gradleProperty("socketCanServerDir").orNull
        ?: if (File.separatorChar == '\\') """\\192.168.0.74\亿道信息2\RD\SW_A\71备份过来的\APP软件版本\CAN_APP\Socket_CAN""" else null
    onVariants(selector().withBuildType("release")) { variant ->
        val applicationId = variant.applicationId.get()
        val createTime = SimpleDateFormat("yyyyMMddHHmmss").format(Date())
        val apkName = "SocketCan_${applicationId}_v${appVersion}_${createTime}.apk"
        variant.outputs.single().outputFileName.set(apkName)
        val taskSuffix = variant.name.replaceFirstChar { it.uppercaseChar() }
        val exportApk = tasks.register<ExportApk>("export${taskSuffix}Apk") {
            description = "Export $apkName to ${releaseDirectory.get().asFile.absolutePath}"
            sourceApk.set(variant.artifacts.get(SingleArtifact.APK).map { it.file(apkName) })
            exportedApk.set(releaseDirectory.map { it.file(apkName) })
        }
        val publishApk = serverRoot?.let { root ->
            val destination = file(root).resolve("v$appVersion").resolve(apkName)
            tasks.register<ExportApk>("copy${taskSuffix}ApkToServer") {
                description = "Copy $apkName to the Socket_CAN server share"
                sourceApk.set(exportApk.flatMap { it.exportedApk })
                exportedApk.set(destination)
            }
        }
        tasks.matching { it.name == "assemble$taskSuffix" }.configureEach {
            dependsOn(publishApk ?: exportApk)
        }
    }
}

dependencies {
    implementation(projects.composeApp)
    implementation(compose.runtime)
    implementation(libs.androidx.activity.compose)
    debugImplementation(compose.uiTooling)
}
