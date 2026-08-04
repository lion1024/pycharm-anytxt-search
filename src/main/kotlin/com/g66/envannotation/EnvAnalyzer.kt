package com.g66.envannotation

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange

/**
 * 判定函数运行环境——纯文本行级扫描，不依赖 Python PSI：
 *  - `if X.is_server:` 块内直接定义的 def  -> is_server
 *  - `if X.is_client:` 块内直接定义的 def  -> is_client
 *  - 对应 `else:` 块内直接定义的 def        -> 相反环境
 * 语义与 g66toolkit (VSCode) 的 pyast.py 一致：只认 env-if 块的直接子级 def。
 * 行扫描而非 PSI 的理由：不依赖 python 插件，构建与运行都更稳定。
 *
 * 返回: def 行号(0-based) -> 环境字符串
 */
object EnvAnalyzer {

    private val IF_REGEX = Regex("""^if\s+\(?[\w.]+\.(is_server|is_client)\)?\s*:$""")
    private val ELSE_REGEX = Regex("""^else\s*:$""")
    private val DEF_REGEX = Regex("""^def\s+""")
    private val BLOCK_REGEX = Regex("""^(if|elif|for|while|with|try|class|async)\b""")

    private val REVERSED = mapOf("is_server" to "is_client", "is_client" to "is_server")

    /** 与 python_decorations.ts 的 isFileNeedDecoration 一致 */
    fun isFileNeedDecoration(path: String): Boolean {
        if (!path.endsWith(".py")) return false
        val normalized = path.replace('\\', '/')
        if (normalized.contains("/cdata/") || normalized.contains("const") || normalized.contains("gmcmd")) {
            return false
        }
        return normalized.contains("/com/")
    }

    private class EnvBlock(val indent: Int, val env: String?, val isElse: Boolean)

    /** 返回: def 行(0-based) -> 环境 */
    fun analyze(document: Document): Map<Int, String> {
        val result = LinkedHashMap<Int, String>()
        val stack = ArrayList<EnvBlock>()
        var inTripleQuote: String? = null
        var parenDepth = 0

        for (line in 0 until document.lineCount) {
            val start = document.getLineStartOffset(line)
            val end = document.getLineEndOffset(line)
            val raw = document.getText(TextRange(start, end))

            // 三引号字符串内的内容跳过，避免把文档字符串里的代码误判为真代码
            if (inTripleQuote != null) {
                if (raw.contains(inTripleQuote)) inTripleQuote = null
                continue
            }
            val openQ = if (raw.trimStart().startsWith("\"\"\"")) "\"\"\"" else if (raw.trimStart().startsWith("'''")) "'''" else null
            if (openQ != null) {
                if (count(raw, openQ) >= 2) inTripleQuote = null else inTripleQuote = openQ
                continue
            }

            parenDepth += count(raw, "(") - count(raw, ")")
            if (parenDepth > 0) continue // 括号续行，跳过

            val trimmed = raw.trimStart(' ', '\t')
            if (trimmed.isEmpty()) continue
            var code = trimmed.trimEnd()
            if (code.startsWith("#")) continue
            // 去掉行尾行内注释（空格+# 起）
            val hashIdx = code.indexOf(" #")
            if (hashIdx >= 0) code = code.substring(0, hashIdx).trimEnd()
            if (code.isEmpty()) continue

            val indent = raw.length - trimmed.length

            when {
                ELSE_REGEX.matches(code) -> {
                    while (stack.isNotEmpty() && stack.last().indent > indent) stack.removeAt(stack.size - 1)
                    val last = stack.lastOrNull()
                    if (last != null && last.indent == indent && last.env != null && !last.isElse) {
                        stack[stack.size - 1] = EnvBlock(indent, REVERSED.getValue(last.env!!), true)
                    } else {
                        stack.add(EnvBlock(indent, null, true))
                    }
                }

                IF_REGEX.matches(code) -> {
                    while (stack.isNotEmpty() && stack.last().indent >= indent) stack.removeAt(stack.size - 1)
                    val env = IF_REGEX.matchEntire(code)!!.groupValues[1]
                    stack.add(EnvBlock(indent, env, false))
                }

                DEF_REGEX.containsMatchIn(code) -> {
                    while (stack.isNotEmpty() && stack.last().indent >= indent) stack.removeAt(stack.size - 1)
                    stack.lastOrNull()?.env?.let { result[line] = it }
                    stack.add(EnvBlock(indent, null, false))
                }

                BLOCK_REGEX.containsMatchIn(code) -> {
                    while (stack.isNotEmpty() && stack.last().indent >= indent) stack.removeAt(stack.size - 1)
                    stack.add(EnvBlock(indent, null, false))
                }

                else -> {
                    // 普通语句：只结束更深的块，不结束同级块
                    while (stack.isNotEmpty() && stack.last().indent > indent) stack.removeAt(stack.size - 1)
                }
            }
        }
        return result
    }

    private fun count(s: String, token: String): Int {
        var i = 0
        var n = 0
        while (true) {
            val idx = s.indexOf(token, i)
            if (idx < 0) break
            n++
            i = idx + token.length
        }
        return n
    }
}
