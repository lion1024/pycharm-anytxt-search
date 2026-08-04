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
        // PyPSI (com.jetbrains.python.psi.*) 所在 bundled 插件。
        // 2024+ 新命名：PythonCore=社区核心 / Pythonid=专业版；2026.2 下用 PythonCore 即可
        bundledPlugin("PythonCore")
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
