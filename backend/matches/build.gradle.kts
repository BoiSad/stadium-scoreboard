plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    // Wspólne klasy pomocnicze do testów (np. MutableClock), używane też przez testy modułu app.
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(libs.versions.java.get().toInt())
}

dependencies {
    api(project(":backend:common"))

    // Spring jest potrzebny adapterom i warstwie aplikacji. Pakiet `domain` nadal go nie importuje;
    // od etapu 5 pilnuje tego test architektury.
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.validation)

    testImplementation(libs.bundles.kotest)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
