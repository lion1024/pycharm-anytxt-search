package com.g66.envannotation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorManagerListener
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.StartupActivity

/**
 * 项目打开后在后台订阅编辑器创建事件（EditorManagerListener，editor.ui 无关），
 * 编辑器创建/释放时转发给 EnvAnnotationManager 分析并叠加标注；订阅后对已打开编辑器补一次。
 *
 * 说明：2026.2 移除了 projectActivity / ApplicationInitializedListener 等启动点，
 * editor.ui 模块在 JDK 25 下仍无法编译（Unresolved reference），
 * 因此用 backgroundPostStartupActivity/startupActivity + EditorManagerListener 替代，
 * 完全不依赖 editor.ui。
 */
class EnvStartupActivity : StartupActivity.DumbAware {

    private val LOG = Logger.getInstance(EnvStartupActivity::class.java)

    override fun runActivity(project: Project) {
        LOG.info("EnvAnnotation: startup activity for ${project.name}")
        ApplicationManager.getApplication().messageBus.connect(project).subscribe(
            EditorManagerListener.TOPIC,
            object : EditorManagerListener {
                override fun editorRegistered(editor: Editor) {
                    EnvAnnotationManager.handleEditor(editor)
                }

                override fun editorReleased(editor: Editor) {
                    EnvAnnotationManager.cleanup(editor)
                }
            }
        )

        // 已打开的编辑器（订阅前已注册）补一次
        ApplicationManager.getApplication().invokeLater {
            val fileManager = FileEditorManager.getInstance(project)
            fileManager.openFiles.forEach { file ->
                fileManager.getAllEditors(file)
                    .filterIsInstance<TextEditor>()
                    .firstOrNull()
                    ?.let { EnvAnnotationManager.handleEditor(it) }
            }
        }
    }
}
