import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // Kotlin 必须 ≥ 2.4.0：PyCharm 2026.2 平台模块的 Kotlin 元数据是 2.4.0
    id("org.jetbrains.kotlin.jvm") version "2.4.0"
    // IntelliJ Platform Gradle Plugin 2.18.1：认识 2026.2 的新模块结构
    id("org.jetbrains.intellij.platform") version "2.18.1"
}

group = "com.g66"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        // PyCharm Professional 2026.2，与本地开发 IDE 对齐（内部版本号 PY-262.8665.369）
        pycharmProfessional("2026.2")
        // EditorFactoryListener / EditorFactoryEvent 所在模块（2026.2 平台拆分后默认不在编译类路径）。
        // 该 jar 为 Java 25 字节码，CI 已用 JDK 25 + Gradle 9.2 读取。
        bundledModule("intellij.platform.editor.ui")
    }
}

intellijPlatform {
    buildSearchableOptions = false
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}
