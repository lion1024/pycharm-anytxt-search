package com.g66.envannotation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.vfs.VirtualFile
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 文件打开时后台分析函数归属环境，在函数定义行行尾叠加灰色斜体标注。
 * 触发时机：
 *  - fileOpened（文档加载完成后触发，天然规避 editorCreated 时文档未加载的问题）
 *  - 文档变更防抖 300ms（编辑后自动刷新）
 * 分析为纯行级扫描，单文件毫秒级。
 */
class EnvFileEditorManagerListener : FileEditorManagerListener {

    private val LOG = Logger.getInstance(EnvFileEditorManagerListener::class.java)

    private val activeInlays = mutableMapOf<Editor, MutableList<Inlay<*>>>()

    private val debouncer = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "EnvAnnotation-debounce").apply { isDaemon = true }
    }

    override fun fileOpened(source: FileEditorManager, file: VirtualFile) {
        // 过滤前先打日志：用于区分"监听器没生效"还是"路径被过滤"
        LOG.info("EnvAnnotation: fileOpened any=${file.path}")
        if (!EnvAnalyzer.isFileNeedDecoration(file.path)) {
            LOG.info("EnvAnnotation: fileOpened skipped ${file.path}")
            return
        }
        LOG.info("EnvAnnotation: fileOpened in-scope ${file.path}")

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
