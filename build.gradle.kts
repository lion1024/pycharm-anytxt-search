import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // Kotlin 必须 ≥ 2.4.0：PyCharm 2026.2 平台模块的 Kotlin 元数据是 2.4.0，
    // 旧编译器（1.9）读不了新元数据，导致全量 Unresolved reference
    id("org.jetbrains.kotlin.jvm") version "2.4.0"
    // IntelliJ Platform Gradle Plugin 2.x：自动处理 IDE 依赖注入编译类路径
    id("org.jetbrains.intellij.platform") version "2.2.1"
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
        // PyCharm Professional 2026.2，与本地开发 IDE 对齐（内部版本号 PY-262.8665.369）。
        // 不依赖任何 python 插件：判端逻辑用纯行级扫描实现（见 EnvAnalyzer）。
        pycharmProfessional("2026.2")
    }
}

intellijPlatform {
    buildSearchableOptions = false
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
