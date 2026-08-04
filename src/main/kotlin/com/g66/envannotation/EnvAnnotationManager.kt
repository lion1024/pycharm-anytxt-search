package com.g66.envannotation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 编辑器创建/释放时分析函数归属环境，在函数定义行行尾叠加灰色斜体标注。
 * 单例：多个 project 的订阅共享同一份状态，避免同一编辑器被重复标注。
 * 触发由 EnvStartupActivity 订阅 EditorManagerListener 后转发到这里。
 *
 * 分析为纯行级扫描，单文件毫秒级；文档变更防抖 300ms 自动刷新。
 */
object EnvAnnotationManager {

    private val LOG = Logger.getInstance(EnvAnnotationManager::class.java)

    private val activeInlays = mutableMapOf<Editor, MutableList<Inlay<*>>>()
    private val documentListeners = mutableMapOf<Editor, DocumentListener>()

    private val debouncer = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "EnvAnnotation-debounce").apply { isDaemon = true }
    }

    /** 编辑器注册时调用（EditorManagerListener.editorRegistered） */
    fun handleEditor(editor: Editor) {
        val file = FileDocumentManager.getInstance().getFile(editor.document)
        LOG.info("EnvAnnotation: editorRegistered, editor=${editor::class.java.simpleName}, file=${file?.path}")
        if (file == null) {
            LOG.warn("EnvAnnotation: cannot resolve virtual file")
            return
        }
        if (!EnvAnalyzer.isFileNeedDecoration(file.path)) {
            LOG.info("EnvAnnotation: file not in scope: ${file.path}")
            return
        }

        if (documentListeners[editor] == null) {
            val listener = object : DocumentListener {
                override fun documentChanged(event: DocumentEvent) {
                    debouncer.schedule({ scheduleAnalysis(editor) }, 300, TimeUnit.MILLISECONDS)
                }
            }
            editor.document.addDocumentListener(listener)
            documentListeners[editor] = listener
        }

        scheduleAnalysis(editor)
    }

    /** 编辑器释放时调用（EditorManagerListener.editorReleased） */
    fun cleanup(editor: Editor) {
        documentListeners.remove(editor)?.let { editor.document.removeDocumentListener(it) }
        activeInlays.remove(editor)?.forEach { it.dispose() }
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
