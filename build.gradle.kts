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
        // PyCharm Professional SDK。
        // 不用 CE：其发行版 pycharm-community-customization 插件 descriptor 有坏 xi:include，
        // 解析失败会导致编译类路径为空。Professional 无此问题，产物可正常安装到 CE。
        pycharmProfessional("2023.2.5")
        // PyPSI (com.jetbrains.python.psi.*) 所在的 bundled 插件。
        // 注意：PythonCore/Pythonid 是 2024+ 的新命名，2023.2 里 python 插件 id 为 com.intellij.python
        bundledPlugin("com.intellij.python")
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
