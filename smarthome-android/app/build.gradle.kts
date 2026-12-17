plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.zhijia.app"
    compileSdk = 37

    // USE_MOCK_API 保留作 Gradle/CI 说明；Debug 可在设置里切「Mock 内建」或「App 接实验室（Wave1）」。
    val useMockApi = true
    val apiBaseUrl = "http://10.0.2.2:8080/v1/"

    defaultConfig {
        applicationId = "com.zhijia.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"
        buildConfigField("boolean", "USE_MOCK_API", useMockApi.toString())
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    // 真 API 才合并 INTERNET。mock 不声明该权限。
    if (!useMockApi) {
        listOf("debug", "release").forEach { name ->
            sourceSets.named(name) {
                manifest.srcFile("src/liveApi/AndroidManifest.xml")
            }
        }
    }

    val repoDebugKeystore = rootProject.layout.projectDirectory.file("debug.keystore").asFile
    check(repoDebugKeystore.isFile) {
        "Missing repo debug keystore at ${repoDebugKeystore.absolutePath}. " +
            "Debug builds must sign with the committed file, not ~/.android/debug.keystore."
    }

    signingConfigs {
        create("zhijiaDebug") {
            storeFile = repoDebugKeystore
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("zhijiaDebug")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.security.crypto)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.paho.mqtt)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
