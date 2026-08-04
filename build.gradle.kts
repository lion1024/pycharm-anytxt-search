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
    // PY = PyCharm Professional。
    // 注意：不能用 PC(社区版)——其 2023.2.5 发行版里 pycharm-community-customization 插件的
    // plugin.xml 含坏的 <xi:include>（tips-pycharm-community.xml 缺失且无 <xi:fallback>），
    // gradle-intellij-plugin 解析失败会导致编译类路径为空。
    // PY 产物与 CE 的 Python 模块 API 完全一致，可正常安装到社区版。
    type.set("PY")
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
