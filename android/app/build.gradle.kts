plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.carwithin"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.xmz28.carwithin"
        minSdk = 26
        targetSdk = 36
        versionCode = 23
        versionName = "1.2.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // 固定签名：CI 从 Secret 解出 keystore（见 build-android.yml），本地构建无此文件时回退 debug 签名。
    // 密码不在仓库里，从环境变量注入；keystore 备份在仓库外 carwithin-150-300-delivery/。
    val ciKeystore = file("ci-release.keystore")
    if (ciKeystore.exists()) {
        signingConfigs {
            create("ci") {
                storeFile = ciKeystore
                storePassword = System.getenv("CARWITHIN_KEYSTORE_PASSWORD")
                keyAlias = "carwithin"
                keyPassword = System.getenv("CARWITHIN_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // 有固定 keystore 用固定签名（各次构建可覆盖升级）；否则用 debug 签名保证可安装。
            signingConfig = if (ciKeystore.exists()) signingConfigs.getByName("ci")
                            else signingConfigs.getByName("debug")
        }
    }
    packaging {
        // DL telemetry uses Bouncy Castle secp256k1 ECDH, not the Picnic signature implementation.
        resources.excludes += "org/bouncycastle/pqc/crypto/picnic/*.bin.properties"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("org.bouncycastle:bcprov-jdk18on:1.79")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303") // Use real JSON parsing in JVM protocol tests.
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
