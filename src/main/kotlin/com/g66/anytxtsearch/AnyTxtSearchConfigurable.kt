package com.g66.anytxtsearch

import com.intellij.openapi.options.Configurable
import com.intellij.openapi.ui.FormBuilder
import com.intellij.ui.components.JBTextField
import javax.swing.JComponent

/**
 * Settings → Tools → "AnyTXT & Everything 搜索" 配置页。
 * 编辑 ATGUI.exe / Everything.exe 的完整路径，写入 AnyTxtSearchConfig（应用级持久化）。
 */
class AnyTxtSearchConfigurable : Configurable {

    private var atguiField: JBTextField? = null
    private var everythingField: JBTextField? = null

    override fun getDisplayName(): String = "AnyTXT & Everything 搜索"

    override fun createComponent(): JComponent {
        val config = AnyTxtSearchConfig.getInstance()
        val atgui = JBTextField(config.state?.atguiPath.orEmpty()).apply {
            columnSize = 60
        }
        val everything = JBTextField(config.state?.everythingPath.orEmpty()).apply {
            columnSize = 60
        }
        atguiField = atgui
        everythingField = everything
        return FormBuilder.createFormBuilder()
            .addLabeledComponent("ATGUI.exe 路径:", atgui)
            .addLabeledComponent("Everything.exe 路径:", everything)
            .addComponentFillVertically(JComponent(), 0)
            .panel
    }

    override fun isModified(): Boolean {
        val config = AnyTxtSearchConfig.getInstance().state ?: return false
        return atguiField?.text != config.atguiPath || everythingField?.text != config.everythingPath
    }

    override fun apply() {
        val config = AnyTxtSearchConfig.getInstance()
        val old = config.state ?: return
        config.state = old.copy(
            atguiPath = atguiField?.text?.trim() ?: old.atguiPath,
            everythingPath = everythingField?.text?.trim() ?: old.everythingPath,
        )
    }

    override fun reset() {
        val config = AnyTxtSearchConfig.getInstance().state ?: return
        atguiField?.text = config.atguiPath
        everythingField?.text = config.everythingPath
    }
}
