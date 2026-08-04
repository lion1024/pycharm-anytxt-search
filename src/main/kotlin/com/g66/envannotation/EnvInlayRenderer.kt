package com.g66.envannotation

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorCustomElementRenderer
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.markup.TextAttributes
import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.Rectangle

/**
 * 行尾灰色文字渲染器，模拟 VSCode g66toolkit 的 after decoration：
 * `def is_opened(self):` 之后叠加 ` # is_server`
 * 接口签名对应 2026 平台（Inlay 参数版）。
 */
class EnvInlayRenderer(private val text: String) : EditorCustomElementRenderer {

    override fun calcWidthInPixels(inlay: Inlay<EditorCustomElementRenderer>): Int {
        val fm = inlay.editor.contentComponent.getFontMetrics(envFont(inlay.editor))
        return fm.stringWidth(text)
    }

    override fun calcHeightInPixels(inlay: Inlay<EditorCustomElementRenderer>): Int {
        return inlay.editor.lineHeight
    }

    override fun paint(
        inlay: Inlay<EditorCustomElementRenderer>,
        g: Graphics,
        targetRegion: Rectangle,
        textAttributes: TextAttributes,
    ) {
        val font = envFont(inlay.editor)
        val fm = inlay.editor.contentComponent.getFontMetrics(font)
        g.color = Color(0x808080)
        g.font = font
        g.drawString(text, targetRegion.x, targetRegion.y + fm.ascent)
    }

    /** 用编辑器当前字体（正体，不斜体），随主题/缩放自适应 */
    private fun envFont(editor: Editor): Font = editor.contentComponent.font.deriveFont(Font.PLAIN)
}
