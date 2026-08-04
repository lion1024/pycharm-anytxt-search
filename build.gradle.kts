plugins {
    id("org.jetbrains.kotlin.jvm") version "1.9.24"
    // IntelliJ Platform Gradle Plugin 2.x：自动处理 IDE 依赖注入编译类路径，
    // 修复 1.x 在 Gradle 8.7 下 IDE 依赖缺失导致全量 Unresolved reference 的问题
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
        // PyCharm Professional SDK。
        // 不用 CE：其发行版 pycharm-community-customization 插件 descriptor 有坏 xi:include，
        // 旧插件解析失败。Professional 无此问题，产物可正常安装到 CE。
        pycharmProfessional("2023.2.5")
        // PyPSI (com.jetbrains.python.psi.*) 所在的 bundled 插件，CE/Pro 均有
        bundledPlugin("PythonCore")
        instrumentationTools()
    }
}

intellijPlatform {
    pluginConfiguration {
        version = project.version.toString()
        sinceBuild = "232"
        untilBuild = "243.*"
    }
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
