package com.g66.envannotation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.impl.EditorImpl
import com.intellij.openapi.fileEditor.FileDocumentManager

/**
 * 打开 Python 文件时后台分析一次函数归属环境，
 * 在函数定义行行尾叠加灰色斜体标注。
 * 性能设计：仅文件打开时计算一次 + 按文件缓存，不随编辑重跑。
 */
class EnvEditorFactoryListener : EditorFactoryListener {

    private val LOG = Logger.getInstance(EnvEditorFactoryListener::class.java)

    private val activeInlays = mutableMapOf<Editor, MutableList<Inlay<*>>>()

    override fun editorCreated(event: EditorFactoryEvent) {
        val editor = event.editor
        LOG.info("EnvAnnotation: editorCreated, editor=${editor::class.java.name}")

        val file = try {
            (editor as? EditorImpl)?.virtualFile
                ?: FileDocumentManager.getInstance().getFile(editor.document)
        } catch (e: Exception) {
            LOG.warn("EnvAnnotation: resolve file failed", e)
            null
        }
        if (file == null) {
            LOG.warn("EnvAnnotation: cannot resolve virtual file, editor=${editor::class.java.name}")
            return
        }
        LOG.info("EnvAnnotation: file=${file.path}, decorate=${EnvAnalyzer.isFileNeedDecoration(file.path)}")
        if (!EnvAnalyzer.isFileNeedDecoration(file.path)) return

        ApplicationManager.getApplication().executeOnPooledThread {
            val result = try {
                ReadAction.compute<Map<Int, String>, RuntimeException> {
                    EnvAnalyzer.analyze(editor.document)
                }
            } catch (e: Exception) {
                LOG.warn("EnvAnnotation: analyze failed for ${file.path}", e)
                emptyMap()
            }
            LOG.info("EnvAnnotation: analyze ${file.path} -> ${result.size} annotations")
            ApplicationManager.getApplication().invokeLater {
                if (editor.isDisposed || editor.project == null) {
                    LOG.warn("EnvAnnotation: editor disposed or no project, skip inlays")
                    return@invokeLater
                }
                try {
                    applyInlays(editor, result)
                } catch (e: Exception) {
                    LOG.warn("EnvAnnotation: applyInlays failed", e)
                }
            }
        }
    }

    override fun editorReleased(event: EditorFactoryEvent) {
        activeInlays.remove(event.editor)?.forEach { it.dispose() }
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
        activeInlays[editor] = inlays
        LOG.info("EnvAnnotation: inserted ${inlays.size} inlays")
    }
}
