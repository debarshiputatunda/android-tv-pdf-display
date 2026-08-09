plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.debarshiputatunda.tvpdfdisplay"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.debarshiputatunda.tvpdfdisplay"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

val verifyBundledAssets by tasks.registering {
    val manifestFile = layout.projectDirectory.file("src/main/assets/bundled_pdfs.json")
    val assetsDirectory = layout.projectDirectory.dir("src/main/assets")
    inputs.file(manifestFile)
    inputs.dir(assetsDirectory)
    doLast {
        @Suppress("UNCHECKED_CAST")
        val entries = groovy.json.JsonSlurper().parse(manifestFile.asFile) as List<Map<String, Any>>
        check(entries.isNotEmpty()) { "At least one bundled PDF is required" }
        check(entries.map { it.getValue("id") }.toSet().size == entries.size) {
            "Bundled PDF IDs must be unique"
        }
        check(entries.map { it.getValue("asset") }.toSet().size == entries.size) {
            "Bundled PDF asset paths must be unique"
        }
        check(
            entries.map { (it.getValue("order") as Number).toInt() }.sorted() ==
                entries.indices.toList(),
        ) {
            "Bundled PDF order must be contiguous from zero"
        }
        entries.forEach { entry ->
            val familyId = (entry["familyId"] as? String)?.takeIf(String::isNotBlank)
            val variant = (entry["variant"] as? String)?.takeIf(String::isNotBlank)
            check((familyId == null) == (variant == null)) {
                "Bundled familyId and variant must be provided together"
            }
            check(variant == null || variant in setOf("portrait", "original")) {
                "Bundled variant must be portrait or original"
            }
        }
        val families = entries.filter { it["familyId"] != null }
            .groupBy { it.getValue("familyId") }
        check(families.values.all { family ->
            family.map { it.getValue("variant") }.toSet().size == family.size
        }) {
            "Bundled family variants must be unique"
        }
        entries.forEach { entry ->
            val asset = assetsDirectory.file(entry.getValue("asset") as String).asFile
            check(asset.extension.equals("pdf", ignoreCase = true) && asset.isFile && asset.length() > 0) {
                "Missing bundled PDF asset: ${asset.path}"
            }
        }
    }
}

tasks.named("preBuild") {
    dependsOn(verifyBundledAssets)
}
