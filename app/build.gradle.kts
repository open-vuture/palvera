import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Release signing key comes from the ignored .secrets/ clone; debug builds do not need it.
val keystorePropertiesFile = rootProject.file(".secrets/release.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.openvuture.palvera"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.openvuture.palvera"
        // 26 is the floor for adaptive icons and app shortcuts, both of which a launcher needs.
        minSdk = 26
        targetSdk = 36
        versionCode = 49
        versionName = "0.6.1"
        // Each minor step from 0.6 on carries a flower name, A to Z (docs/releasing.md); blank for 0.5.
        buildConfigField("String", "RELEASE_NAME", "\"Azalea\"")
        // -PpalveraUpdateSource=test asks the server in the local, untracked property palveraTestReleasesUrl (docs/update-check.md).
        val updateReleasesUrl = when (val source = providers.gradleProperty("palveraUpdateSource").getOrElse("github")) {
            "github" -> "https://api.github.com/repos/open-vuture/palvera/releases/latest"
            "test" -> providers.gradleProperty("palveraTestReleasesUrl").orNull
                ?: error("palveraUpdateSource=test needs palveraTestReleasesUrl in ~/.gradle/gradle.properties")
            else -> error("palveraUpdateSource must be github or test, not $source")
        }
        buildConfigField("String", "UPDATE_RELEASES_URL", "\"$updateReleasesUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            keystoreProperties.getProperty("storeFile")?.let {
                storeFile = keystorePropertiesFile.parentFile.resolve(it)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Fail only when a release is actually built, so debug builds work without the key.
            if (!keystorePropertiesFile.exists()) {
                gradle.taskGraph.whenReady {
                    if (allTasks.any { it.name.contains("Release") }) {
                        throw GradleException(
                            "Missing $keystorePropertiesFile. A release APK signed with another " +
                                "key would not upgrade an existing install.",
                        )
                    }
                }
            }
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            // Lets a debug build sit next to a release build on the same device.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

    sourceSets {
        getByName("main").java.srcDirs("src/main/kotlin")
        getByName("test").java.srcDirs("src/test/kotlin")
        getByName("androidTest").java.srcDirs("src/androidTest/kotlin")
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // Version nagging is noise on every run and does not describe a defect.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // On-device subject segmentation for the depth effect. docs/dependencies.md says why.
    implementation(libs.litert)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.window.size)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
}
