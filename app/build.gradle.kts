plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
    kotlin("kapt") version "2.2.0"
}

val foodApi = providers.gradleProperty("pepsfood.api").orElse("https://api.pepsgoal.fr").get()
require(foodApi.isEmpty() || Regex("https://[a-zA-Z0-9.-]+(:[0-9]+)?").matches(foodApi))

android {
    namespace = "fr.pepsfood.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "fr.pepsfood.app"
        manifestPlaceholders["appAuthRedirectScheme"]="fr.pepsfood.app"
        minSdk = 26
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "FOOD_API", "\"$foodApi\"")
        versionCode = 2
        versionName = "0.2.0"
    }
    buildTypes { debug { applicationIdSuffix = ".debug"; manifestPlaceholders["appAuthRedirectScheme"]="fr.pepsfood.app.debug" } }
    testOptions.unitTests.isIncludeAndroidResources = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
}
kotlin { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
dependencies {
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.06.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("net.openid:appauth:0.11.1")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    kapt("androidx.room:room-compiler:2.7.2")
    testImplementation(platform("androidx.compose:compose-bom:2025.06.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("junit:junit:4.13.2")
}
