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
        // PyCharm Professional 2026.2，与本地开发 IDE 对齐（内部版本号 PY-262.8665.369）。
        // 不依赖任何 python 插件：判端逻辑用纯行级扫描实现（见 EnvAnalyzer），
        // 规避 PyCharm 发行版内置插件 descriptor 损坏（cwm-plugin）导致的解析不稳定，
        // 也绕开 python 插件未发布到 Marketplace Maven 仓库的问题。
        pycharmProfessional("2026.2")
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
