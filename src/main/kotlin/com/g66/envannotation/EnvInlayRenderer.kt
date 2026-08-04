package com.g66.envannotation

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.colors.TextAttributes
import com.intellij.openapi.editor.ex.util.EditorCustomElementRenderer
import java.awt.Color
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics
import java.awt.Rectangle

/**
 * 行尾灰色斜体文字渲染器，模拟 VSCode g66toolkit 的 after decoration：
 * `def is_opened(self):` 之后叠加 ` # is_server`
 */
class EnvInlayRenderer(private val text: String) : EditorCustomElementRenderer {

    override fun calcSizeInPixels(editor: Editor, font: Font): Dimension {
        val fm = editor.contentComponent.getFontMetrics(font.deriveFont(Font.ITALIC))
        return Dimension(fm.stringWidth(text), fm.height)
    }

    override fun paint(editor: Editor, g: Graphics, targetRegion: Rectangle, textAttributes: TextAttributes?) {
        val fm = editor.contentComponent.getFontMetrics(g.font.deriveFont(Font.ITALIC))
        g.color = Color(0x808080)
        g.font = g.font.deriveFont(Font.ITALIC)
        g.drawString(text, targetRegion.x, targetRegion.y + fm.ascent)
    }
}
