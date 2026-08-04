plugins {
    id("org.jetbrains.kotlin.jvm") version "1.9.24"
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
        // PyCharm Professional 2026.2，与本地开发 IDE 对齐（内部版本号 PY-262.8665.369）
        pycharmProfessional("2026.2")
        // PyPSI (com.jetbrains.python.psi.*) 所在 python 插件。
        // 注意：不用 bundledPlugin("PythonCore")——它依赖扫描 PyCharm 发行版内置插件 descriptor，
        // 而 2026.2 发行版里 cwm-plugin 的 descriptor 是坏的，会导致扫描结果不稳定（类路径时有时无）。
        // 改从 JetBrains Marketplace 独立解析（插件 631），版本 262.9437.65 兼容 262 构建。
        plugin("com.jetbrains.python", "262.9437.65")
    }
}

intellijPlatform {
    buildSearchableOptions = false
}

tasks {
    compileKotlin {
        kotlinOptions.jvmTarget = "17"
    }

    compileTestKotlin {
        kotlinOptions.jvmTarget = "17"
    }
}
