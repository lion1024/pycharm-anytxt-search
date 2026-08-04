package com.g66.envannotation

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactoryEvent
import com.intellij.openapi.editor.EditorFactoryListener
import com.intellij.openapi.editor.inlay.Inlay
import com.intellij.openapi.editor.impl.EditorImpl
import com.intellij.psi.PsiManager
import com.jetbrains.python.psi.PyFile

/**
 * 打开 Python 文件时后台分析一次函数归属环境，
 * 在函数定义行行尾叠加灰色斜体标注。
 * 性能设计：仅文件打开时计算一次 + 按文件缓存，不随编辑重跑。
 */
class EnvEditorFactoryListener : EditorFactoryListener {

    private val activeInlays = mutableMapOf<Editor, MutableList<Inlay<*>>>()

    override fun editorCreated(event: EditorFactoryEvent) {
        val editor = event.editor as? EditorImpl ?: return
        val file = editor.virtualFile ?: return
        if (!EnvAnalyzer.isFileNeedDecoration(file.path)) return

        ApplicationManager.getApplication().executeOnPooledThread {
            val result = ReadAction.compute<Map<Int, String>, RuntimeException> {
                val project = editor.project ?: return@compute emptyMap()
                val pyFile = PsiManager.getInstance(project).findFile(file) as? PyFile ?: return@compute emptyMap()
                EnvAnalyzer.analyze(editor.document, pyFile)
            }
            ApplicationManager.getApplication().invokeLater {
                if (editor.isDisposed || editor.project == null) return@invokeLater
                applyInlays(editor, result)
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
    }
}
