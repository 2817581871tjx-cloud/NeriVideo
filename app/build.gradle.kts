import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "moe.ouom.nerivideo"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "moe.ouom.nerivideo"
        minSdk = 28
        targetSdk = 36
        versionCode = 28
        versionName = "1.3.13"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        externalNativeBuild {
            cmake {
                cppFlags += listOf("-fexceptions", "-frtti", "-O2")
                arguments += listOf("-DANDROID_STL=c++_static")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    // 发布签名从环境变量或本地 keystore/keystore.properties 读取（后者已加入 .gitignore，不随源码公开）
    val keystoreProps = Properties().apply {
        val propsFile = rootProject.file("keystore/keystore.properties")
        if (propsFile.exists()) propsFile.inputStream().use { load(it) }
    }
    fun signingValue(propKey: String, envKey: String): String? =
        System.getenv(envKey)?.takeIf { it.isNotBlank() }
            ?: keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }

    val releaseStorePath = signingValue("storeFile", "NERIVIDEO_KEYSTORE")
    val releaseStorePassword = signingValue("storePassword", "NERIVIDEO_STORE_PASSWORD")
    val releaseKeyAlias = signingValue("keyAlias", "NERIVIDEO_KEY_ALIAS")
    val releaseKeyPassword = signingValue("keyPassword", "NERIVIDEO_KEY_PASSWORD")
    val releaseKeystoreFile = releaseStorePath?.let { rootProject.file(it) }
    val hasReleaseKeystore = releaseKeystoreFile?.exists() == true &&
        releaseStorePassword != null && releaseKeyAlias != null && releaseKeyPassword != null

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = releaseKeystoreFile!!
                storePassword = releaseStorePassword!!
                keyAlias = releaseKeyAlias!!
                keyPassword = releaseKeyPassword!!
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            if (hasReleaseKeystore) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
    lint {
        // 发布包不做 lintVital 阻塞（离线环境无法解析 lint 附加依赖）
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    // HDR→SDR 色调映射与画面校准走 Media3 的 OpenGL 视频效果管线（DefaultVideoFrameProcessor / RgbMatrix）
    implementation("androidx.media3:media3-effect:1.11.1")
    implementation("io.github.anilbeesetti:nextlib-media3ext:1.11.1-0.19.0")
}
