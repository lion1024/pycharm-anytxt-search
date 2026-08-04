package com.g66.envannotation

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.StartupActivity

/**
 * 项目打开后在后台轮询已打开的编辑器（editor.ui 无关），
 * 把新出现的编辑器交给 EnvAnnotationManager 分析并叠加标注，1s 内必然生效。
 *
 * 2026.2 中多种注册点/事件不可用，故采用最朴素的轮询兜底：
 *  - projectActivity EP 已移除；ApplicationInitializedListener 已移除
 *  - EditorManagerListener 不存在；editorFactoryListener（editor.ui）编译不过
 * 引导用 backgroundPostStartupActivity/startupActivity（StartupActivity 类仍存在）。
 */
class EnvStartupActivity : StartupActivity.DumbAware {

    private val LOG = Logger.getInstance(EnvStartupActivity::class.java)

    override fun runActivity(project: Project) {
        LOG.info("EnvAnnotation: startup activity for ${project.name}")
        EnvAnnotationManager.startPolling(project)
    }
}
