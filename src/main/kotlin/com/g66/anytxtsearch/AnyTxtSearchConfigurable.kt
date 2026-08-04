package com.g66.anytxtsearch

import com.intellij.openapi.options.Configurable
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JTextField

/**
 * Settings → Tools → "AnyTXT & Everything 搜索" 配置页。
 * 编辑 ATGUI.exe / Everything.exe 的完整路径，写入 AnyTxtSearchConfig（应用级持久化）。
 * 纯 Swing 布局，不依赖 FormBuilder（2026.2 中不存在）。
 */
class AnyTxtSearchConfigurable : Configurable {

    private var atguiField: JTextField? = null
    private var everythingField: JTextField? = null

    override fun getDisplayName(): String = "AnyTXT & Everything 搜索"

    override fun createComponent(): JComponent {
        val config = AnyTxtSearchConfig.getInstance()
        val atgui = JTextField(config.state?.atguiPath.orEmpty())
        val everything = JTextField(config.state?.everythingPath.orEmpty())
        atguiField = atgui
        everythingField = everything

        val panel = JPanel(GridBagLayout())
        val labelGbc = { x: Int, y: Int ->
            GridBagConstraints().apply {
                gridx = x; gridy = y
                weightx = 0.0
                anchor = GridBagConstraints.WEST
                insets = Insets(4, 4, 4, 8)
            }
        }
        val fieldGbc = { x: Int, y: Int ->
            GridBagConstraints().apply {
                gridx = x; gridy = y
                weightx = 1.0
                fill = GridBagConstraints.HORIZONTAL
                insets = Insets(4, 4, 4, 8)
            }
        }
        panel.add(JLabel("ATGUI.exe 路径:"), labelGbc(0, 0))
        panel.add(atgui, fieldGbc(1, 0))
        panel.add(JLabel("Everything.exe 路径:"), labelGbc(0, 1))
        panel.add(everything, fieldGbc(1, 1))
        return panel
    }

    override fun isModified(): Boolean {
        val config = AnyTxtSearchConfig.getInstance().state ?: return false
        return atguiField?.text != config.atguiPath || everythingField?.text != config.everythingPath
    }

    override fun apply() {
        val config = AnyTxtSearchConfig.getInstance()
        val state = config.state ?: return
        state.atguiPath = atguiField?.text?.trim() ?: state.atguiPath
        state.everythingPath = everythingField?.text?.trim() ?: state.everythingPath
    }

    override fun reset() {
        val config = AnyTxtSearchConfig.getInstance().state ?: return
        atguiField?.text = config.atguiPath
        everythingField?.text = config.everythingPath
    }
}
