package com.g66.envannotation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.project.Project
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 分析函数归属环境并在函数定义行行尾叠加灰色斜体标注。
 * 单例：多个 project 的轮询共享同一份状态，避免同一编辑器重复标注。
 *
 * 触发机制：EnvStartupActivity 启动轮询 FileEditorManager.openFiles，
 * 每个编辑器首次出现时挂文档监听并分析；文档变更防抖 300ms 自动刷新。
 * 纯行级扫描，单文件毫秒级。
 */
object EnvAnnotationManager {

    private val LOG = Logger.getInstance(EnvAnnotationManager::class.java)

    private val activeInlays = mutableMapOf<Editor, MutableList<Inlay<*>>>()
    /** 见过的编辑器（含不在范围内的），轮询据此跳过已处理对象，避免重复分析/刷日志 */
    private val handledEditors = mutableSetOf<Editor>()
    private val pollingProjects = mutableSetOf<Project>()

    private val debouncer = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "EnvAnnotation-debounce").apply { isDaemon = true }
    }

    /** 启动对某 project 已打开编辑器的周期轮询（每 1s，幂等） */
    fun startPolling(project: Project) {
        if (!pollingProjects.add(project)) return
        debouncer.scheduleWithFixedDelay({
            if (project.isDisposed) return@scheduleWithFixedDelay
            ApplicationManager.getApplication().invokeLater {
                if (project.isDisposed) return@invokeLater
                pollOpenEditors(project)
            }
        }, 1, 1, TimeUnit.SECONDS)
    }

    private fun pollOpenEditors(project: Project) {
        val fileManager = FileEditorManager.getInstance(project)
        fileManager.openFiles.forEach { file ->
            val editor = fileManager.getAllEditors(file)
                .filterIsInstance<TextEditor>()
                .firstOrNull()
                ?.editor
                ?: return@forEach
            handleEditor(editor)
        }
    }

    /** 处理一个新出现的编辑器（已处理过则跳过） */
    fun handleEditor(editor: Editor) {
        if (!handledEditors.add(editor)) return

        val file = FileDocumentManager.getInstance().getFile(editor.document)
        LOG.info("EnvAnnotation: handleEditor, editor=${editor::class.java.simpleName}, file=${file?.path}")
        if (file == null) {
            LOG.warn("EnvAnnotation: cannot resolve virtual file")
            return
        }
        if (!EnvAnalyzer.isFileNeedDecoration(file.path)) {
            LOG.info("EnvAnnotation: file not in scope: ${file.path}")
            return
        }

        editor.document.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                debouncer.schedule({ scheduleAnalysis(editor) }, 300, TimeUnit.MILLISECONDS)
            }
        })

        scheduleAnalysis(editor)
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
