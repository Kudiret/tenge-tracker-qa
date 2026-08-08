plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "io.tenge.tracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.tenge.tracker"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // Раннер AndroidX для Espresso-тестов
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Заложенные дефекты доступны только в debug-сборке
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            // Аудит APK проверяет, что release не отлаживаемый и без резервного копирования
            isDebuggable = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        viewBinding = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Модульные тесты выполняются на JUnit 5 — работают на любой машине без эмулятора
                val includeTags = (project.findProperty("includeTags") as String?)
                    ?.split(',')?.map { tag -> tag.trim() }?.filter { tag -> tag.isNotEmpty() }
                    .orEmpty()

                it.useJUnitPlatform {
                    if (includeTags.isNotEmpty()) includeTags(*includeTags.toTypedArray())
                }

                // Набор заложенных дефектов задаётся при запуске:
                //   ./gradlew :app:testDebugUnitTest -Pdefects=M01
                val defects = (project.findProperty("defects") as String?).orEmpty()
                it.environment("TENGE_DEFECTS", defects)
                // Robolectric не видит переменные окружения — дублируем системным свойством
                it.systemProperty("tenge.defects", defects)

                it.testLogging {
                    events("passed", "skipped", "failed")
                }
            }
        }
    }

    packaging {
        resources.excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.kotlin_module")
    }
}

ksp {
    // Схема БД экспортируется — на ней строятся тесты миграций
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.coroutines.android)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // --- Модульные тесты (JVM) ---
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.mockk)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    // Robolectric работает на JUnit 4 — vintage-движок запускает такие тесты
    // на той же платформе, что и остальные тесты на JUnit 5
    testRuntimeOnly(libs.junit.vintage.engine)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.room.testing)

    // --- Инструментальные тесты (эмулятор / устройство) ---
    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.espresso.contrib)
    androidTestImplementation(libs.espresso.intents)
    androidTestImplementation(libs.uiautomator)
    androidTestImplementation(libs.room.testing)
}
