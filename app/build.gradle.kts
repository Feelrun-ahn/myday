import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
}

// NEIS 키는 local.properties 에서만 읽는다 (NEIS_API.md §키 관리)
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "kr.myday.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "kr.myday.app"
        minSdk = 26                 // README §2
        targetSdk = 36                // Android 16. 2026-08-31 부터 필수
        versionCode = 1
        versionName = "1.0"
        // NEIS 키는 릴리스에서 앱에 넣지 않는다. Worker 프록시가 대신 들고 있다.
        // 로컬 개발 중 프록시 없이 붙고 싶을 때만 채운다.
        buildConfigField(
            "String", "NEIS_KEY",
            "\"${localProps.getProperty("NEIS_KEY") ?: ""}\""
        )
        buildConfigField(
            "String", "WORKER_BASE",
            "\"${localProps.getProperty("WORKER_BASE") ?: ""}\""
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true   // minSdk 26 에서 java.time 전체 사용
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.2")

    implementation(libs.androidx.core.ktx)
    implementation(libs.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.navigation.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)

    implementation(libs.work.runtime)

    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)

    implementation(libs.okhttp)
    debugImplementation(libs.okhttp.logging)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)

    // 워치 연동 (Data Layer)
    implementation(libs.play.services.wearable)

    // 시간표 사진 읽기 (기기 내 처리, 사진은 서버로 안 보낸다)
    implementation(libs.mlkit.text.korean)

    // QR 코드 생성 (코어만 — 스캔 기능은 안 쓴다)
    implementation(libs.zxing.core)
}
