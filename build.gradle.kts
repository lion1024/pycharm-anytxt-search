plugins {
    id("org.jetbrains.kotlin.jvm") version "1.9.24"
    id("org.jetbrains.intellij") version "1.17.4"
}

group = "com.g66"
version = "1.0.0"

repositories {
    mavenCentral()
}

intellij {
    // PC = PyCharm Community（专业版用 "PY"）
    type.set("PC")
    version.set("2023.2.5")
    pluginName.set("g66-env-annotation")
    updateSinceUntilBuild.set(true)
}

tasks {
    patchPluginXml {
        sinceBuild.set("232")
        untilBuild.set("243.*")
    }

    compileKotlin {
        kotlinOptions.jvmTarget = "17"
    }

    compileTestKotlin {
        kotlinOptions.jvmTarget = "17"
    }
}
