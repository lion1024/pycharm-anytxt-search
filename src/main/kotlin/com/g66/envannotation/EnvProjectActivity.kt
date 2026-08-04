package com.g66.envannotation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManagerListener
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import com.intellij.openapi.vfs.VirtualFile
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 项目打开后订阅"文件加载/打开"事件，文件打开或文档加载时后台分析函数归属环境，
 * 在函数定义行行尾叠加灰色斜体标注。不依赖 editor.ui 模块。
 *
 * 触发信号（多重冗余，任一命中即生效）：
 *  - FileDocumentManagerListener.fileContentLoaded：文档加载完成时触发（app 级总线）。
 *  - FileEditorManagerListener.fileOpened：2026.2 平台不发布该事件，作冗余保留。
 *  - 周期扫描兜底：每 2s 检查已打开文件，事件全部失效时也保证标注，响应延迟 ≤ 2s。
 */
class EnvProjectActivity : ProjectActivity {

    private val LOG = Logger.getInstance(EnvProjectActivity::class.java)

    private val activeInlays = mutableMapOf<Editor, MutableList<Inlay<*>>>()
    private val documentListeners = mutableMapOf<Editor, DocumentListener>()
    /** 兜底扫描已处理过的文件路径，避免每次 2s 扫描重复分析 */
    private val pollSeen = mutableSetOf<String>()

    private val debouncer = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "EnvAnnotation-debounce").apply { isDaemon = true }
    }

    override suspend fun execute(project: Project) {
        LOG.info("EnvAnnotation: project activity for ${project.name}")

        // 触发 1：文档加载完成（app 级总线）
        ApplicationManager.getApplication().messageBus.connect(project).subscribe(
            FileDocumentManagerListener.TOPIC,
            object : FileDocumentManagerListener {
                override fun fileContentLoaded(file: VirtualFile, document: Document) {
                    if (file.path.endsWith(".py")) LOG.info("EnvAnnotation: fileContentLoaded ${file.path}")
                    ApplicationManager.getApplication().invokeLater {
                        handleFileLoaded(project, file)
                    }
                }
            }
        )

        // 触发 2：fileOpened（2026.2 不发布，冗余保留）
        project.messageBus.connect(project).subscribe(
            FileEditorManagerListener.FILE_EDITOR_MANAGER,
            object : FileEditorManagerListener {
                override fun fileOpened(source: FileEditorManager, file: VirtualFile) {
                    LOG.info("EnvAnnotation: fileOpened ${file.path}")
                    ApplicationManager.getApplication().invokeLater {
                        handleFileLoaded(project, file)
                    }
                }
            }
        )

        val fileManager = FileEditorManager.getInstance(project)

        // 触发 3：启动时对已打开文件补一次
        ApplicationManager.getApplication().invokeLater {
            fileManager.openFiles.forEach { file ->
                if (pollSeen.add(file.path)) handleFileLoaded(project, file)
            }
        }

        // 触发 4（兜底）：周期扫描已打开文件，保证事件失效时仍能标注
        debouncer.scheduleWithFixedDelay({
            if (project.isDisposed) return@scheduleWithFixedDelay
            ApplicationManager.getApplication().invokeLater {
                if (project.isDisposed) return@invokeLater
                fileManager.openFiles.forEach { file ->
                    if (pollSeen.add(file.path)) handleFileLoaded(project, file)
                }
            }
        }, 2, 2, TimeUnit.SECONDS)
    }

    private fun handleFileLoaded(project: Project, file: VirtualFile) {
        LOG.info("EnvAnnotation: fileLoaded ${file.path}")
        if (!EnvAnalyzer.isFileNeedDecoration(file.path)) {
            LOG.info("EnvAnnotation: fileLoaded skipped ${file.path}")
            return
        }

        val editor = findEditor(project, file)
        if (editor == null) {
            LOG.info("EnvAnnotation: no editor yet for ${file.path}, poll will retry")
            return
        }
        decorate(editor)
    }

    private fun findEditor(project: Project, file: VirtualFile): Editor? {
        return FileEditorManager.getInstance(project).getAllEditors(file)
            .filterIsInstance<TextEditor>()
            .firstOrNull()
            ?.editor
    }

    private fun decorate(editor: Editor) {
        attachDocumentListener(editor)
        scheduleAnalysis(editor)
    }

    private fun attachDocumentListener(editor: Editor) {
        if (documentListeners[editor] != null) return
        val listener = object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                debouncer.schedule({ scheduleAnalysis(editor) }, 300, TimeUnit.MILLISECONDS)
            }
        }
        editor.document.addDocumentListener(listener)
        documentListeners[editor] = listener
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
