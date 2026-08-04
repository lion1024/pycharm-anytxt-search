package com.g66.envannotation

import com.intellij.openapi.application.ApplicationInitializedListener
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.project.ProjectManagerListener
import com.intellij.openapi.vfs.VirtualFile
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 应用初始化后订阅"文件打开"消息总线事件（FileEditorManagerListener.FILE_EDITOR_MANAGER），
 * 不依赖扩展点注册（2026.2 中 fileEditorManagerListener EP 未生效）。
 * 文件打开/文档变更时后台分析函数归属环境，在函数定义行行尾叠加灰色斜体标注。
 */
class EnvApplicationInitializedListener : ApplicationInitializedListener {

    private val LOG = Logger.getInstance(EnvApplicationInitializedListener::class.java)

    private val activeInlays = mutableMapOf<Editor, MutableList<Inlay<*>>>()

    private val debouncer = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "EnvAnnotation-debounce").apply { isDaemon = true }
    }

    override fun componentsInitialized() {
        LOG.info("EnvAnnotation: app initialized, subscribing project open")

        ApplicationManager.getApplication().messageBus.connect().subscribe(
            ProjectManager.TOPIC,
            object : ProjectManagerListener {
                override fun projectOpened(project: Project) {
                    subscribeFileOpened(project)
                }
            }
        )

        ProjectManager.getInstance().openProjects.forEach { subscribeFileOpened(it) }
    }

    private fun subscribeFileOpened(project: Project) {
        LOG.info("EnvAnnotation: subscribe fileOpened for project ${project.name}")
        project.messageBus.connect(project).subscribe(
            FileEditorManagerListener.FILE_EDITOR_MANAGER,
            object : FileEditorManagerListener {
                override fun fileOpened(source: FileEditorManager, file: VirtualFile) {
                    handleFileOpened(source, file)
                }
            }
        )
    }

    private fun handleFileOpened(source: FileEditorManager, file: VirtualFile) {
        LOG.info("EnvAnnotation: fileOpened any=${file.path}")
        if (!EnvAnalyzer.isFileNeedDecoration(file.path)) {
            LOG.info("EnvAnnotation: fileOpened skipped ${file.path}")
            return
        }

        val editor = source.selectedTextEditor
        if (editor == null) {
            LOG.warn("EnvAnnotation: no selected editor for ${file.path}")
            return
        }

        attachDocumentListener(editor)
        scheduleAnalysis(editor)
    }

    private fun attachDocumentListener(editor: Editor) {
        val document = editor.document
        document.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                debouncer.schedule({ scheduleAnalysis(editor) }, 300, TimeUnit.MILLISECONDS)
            }
        })
    }

    private fun scheduleAnalysis(editor: Editor) {
        ApplicationManager.getApplication().executeOnPooledThread {
            try {
                val result = ReadAction.compute<Map<Int, String>, RuntimeException> {
                    EnvAnalyzer.analyze(editor.document)
                }
                LOG.info("EnvAnnotation: analyze ${editor.document.lineCount} lines -> ${result.size} annotations")
                ApplicationManager.getApplication().invokeLater {
                    if (editor.isDisposed) return@invokeLater
                    applyInlays(editor, result)
                }
            } catch (t: Throwable) {
                LOG.error("EnvAnnotation: analyze failed", t)
            }
        }
    }

    private fun applyInlays(editor: Editor, result: Map<Int, String>) {
        activeInlays.remove(editor)?.forEach { it.dispose() }

        val inlays = mutableListOf<Inlay<*>>()
        val document = editor.document
        val lineCount = document.lineCount

        result.forEach { (line, env) ->
            if (line >= lineCount) return@forEach
            val lineEnd = document.getLineEndOffset(line)
            val inlay = editor.inlayModel.addAfterLineEndElement(
                lineEnd,
                false,
                EnvInlayRenderer(" # $env"),
            ) ?: return@forEach
            inlays.add(inlay)
        }
        LOG.info("EnvAnnotation: inserted ${inlays.size} inlays")
        activeInlays[editor] = inlays
    }
}
