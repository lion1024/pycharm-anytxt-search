package com.g66.anytxtsearch

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys

/** 用 AnyTXT Searcher 全文检索选中文本（Ctrl+Alt+A / 编辑器右键菜单） */
class AnyTxtSearchAction : AnAction() {
    override fun actionPerformed(e: AnActionEvent) {
        ExternalSearcher.launch(e.project, SearchEngine.ANYTXT, selectedText(e))
    }
}

/** 用 Everything 按文件名检索选中文本（Ctrl+Alt+E / 编辑器右键菜单） */
class EverythingSearchAction : AnAction() {
    override fun actionPerformed(e: AnActionEvent) {
        ExternalSearcher.launch(e.project, SearchEngine.EVERYTHING, selectedText(e))
    }
}

private fun selectedText(e: AnActionEvent): String? =
    e.getData(CommonDataKeys.EDITOR)?.selectionModel?.selectedText?.trim()
