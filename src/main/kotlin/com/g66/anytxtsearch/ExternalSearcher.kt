package com.g66.anytxtsearch

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.notification.Notifications
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import java.nio.file.Files
import java.nio.file.Paths

/** 外部搜索引擎 */
enum class SearchEngine(val label: String) {
    ANYTXT("ATGUI.exe"),
    EVERYTHING("Everything.exe");

    fun exePath(): String = when (this) {
        ANYTXT -> AnyTxtSearchConfig.getInstance().state?.atguiPath.orEmpty()
        EVERYTHING -> AnyTxtSearchConfig.getInstance().state?.everythingPath.orEmpty()
    }

    fun args(query: String): List<String> = when (this) {
        // AnyTXT 必须带 /s，否则弹出帮助界面
        ANYTXT -> listOf("/s", query)
        EVERYTHING -> listOf("-search", query)
    }

    fun prompt(): String = when (this) {
        ANYTXT -> "输入 AnyTXT 全文检索关键词"
        EVERYTHING -> "输入 Everything 文件名检索关键词"
    }
}

/**
 * 取词并启动外部搜索引擎 GUI。
 * 取词顺序：编辑器选中文本 → 弹输入框。路径缺失/启动失败弹通知（可直达设置页）。
 */
object ExternalSearcher {

    private const val NOTIFICATION_GROUP = "com.g66.anytxtsearch"

    fun launch(project: Project?, engine: SearchEngine, selection: String?) {
        var query = selection?.trim() ?: ""
        if (query.isEmpty()) {
            val input = Messages.showInputDialog(project, engine.prompt(), "搜索", Messages.getQuestionIcon())
                ?: return
            query = input.trim()
        }
        if (query.isEmpty()) return

        val exePath = engine.exePath()
        if (exePath.isBlank() || !Files.exists(Paths.get(exePath))) {
            notifyMissingExe(project, engine, exePath)
            return
        }

        try {
            // GUI 应用：start() 即返回，不等待子进程退出
            ProcessBuilder(listOf(exePath) + engine.args(query)).start()
        } catch (t: Throwable) {
            val notification = NotificationGroupManager.getInstance()
                .getNotificationGroup(NOTIFICATION_GROUP)
                .createNotification("启动 ${engine.label} 失败", t.message ?: t.toString(), NotificationType.ERROR)
            Notifications.Bus.notify(notification, project)
        }
    }

    private fun notifyMissingExe(project: Project?, engine: SearchEngine, exePath: String) {
        val notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(
                "未找到 ${engine.label}",
                "路径：${exePath.ifBlank { "（未配置）" }}\n请在设置中修改。",
                NotificationType.WARNING,
            )
        notification.addAction(object : AnAction("打开设置") {
            override fun actionPerformed(e: AnActionEvent) {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, AnyTxtSearchConfigurable::class.java)
            }
        })
        Notifications.Bus.notify(notification, project)
    }
}
