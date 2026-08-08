plugins {
    id("java")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

val aspectjAgent: Configuration by configurations.creating

dependencies {
    testImplementation(libs.appium.java.client)
    testImplementation(libs.selenium.java)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.allure.junit5)

    aspectjAgent(libs.aspectjweaver)
}

tasks.test {
    useJUnitPlatform()

    // Allure собирает шаги через AspectJ-агент
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-javaagent:${aspectjAgent.singleFile}")
    })

    systemProperty("allure.results.directory", "${rootProject.projectDir}/allure-results")
    systemProperty("appium.server", System.getProperty("appium.server", "http://127.0.0.1:4723"))
    systemProperty("apk.path", System.getProperty("apk.path", ""))
    systemProperty("device.name", System.getProperty("device.name", "Android Device"))

    testLogging {
        events("passed", "skipped", "failed")
        showStandardStreams = false
    }

    // Без подключённого устройства модуль пропускается, а не падает
    ignoreFailures = false
}
