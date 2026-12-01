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
    ndkVersion = "27.0.12077973"

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = appVersion.replace(".", "").toInt()
        versionName = appVersion
        externalNativeBuild {
            cmake {
                // NDK r27 requires this flag to emit 16 KB page-size compatible .so files.
                arguments += listOf("-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
            }
        }
    }

    flavorDimensions += "version"

    productFlavors {
        create("original") {
            dimension = "version"
            applicationId = "com.example.socketcan"
        }
        create("androidSettings") {
            dimension = "version"
            applicationId = "android.test.settings"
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
    signingConfigs {
        create("release") {
            storeFile = file("../platform.jks")
            keyAlias = "android"
            keyPassword = "android"
            storePassword = "android"
        }
    }
    buildTypes {
        debug {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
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
        tasks.matching { it.name == "assemble$taskSuffix" }.configureEach {
            dependsOn(exportApk)
        }
    }
}

dependencies {
    implementation(projects.composeApp)
    implementation(compose.runtime)
    implementation(libs.androidx.activity.compose)
    debugImplementation(compose.uiTooling)
}
