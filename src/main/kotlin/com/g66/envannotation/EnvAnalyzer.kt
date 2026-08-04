package com.g66.envannotation

import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiElement
import com.jetbrains.python.psi.PyFile
import com.jetbrains.python.psi.PyFunction
import com.jetbrains.python.psi.PyIfStatement
import com.jetbrains.python.psi.PyRecursiveElementVisitor

/**
 * 判定函数运行环境，逻辑与 g66toolkit (VSCode) 的 pyast.py 保持一致：
 *  - 函数定义在 `if Env.is_server:` 分支体内  -> is_server
 *  - 函数定义在 `if Env.is_client:` 分支体内  -> is_client
 *  - 对应 else 分支体内的函数标记为相反环境
 *  - 只统计 if 的直接子级 FunctionDef（与 pyast 的 capture_defs 一致）
 *
 * 返回: def 行号(0-based) -> 环境字符串
 */
object EnvAnalyzer {

    private val CONDITION_REGEX = Regex("^[\\w.]+\\.(is_server|is_client)$")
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

    /** 返回: def 行(0-based) -> 环境 */
    fun analyze(document: Document, pyFile: PyFile): Map<Int, String> {
        val result = LinkedHashMap<Int, String>()
        val visitor = object : PyRecursiveElementVisitor() {
            override fun visitPyIfStatement(node: PyIfStatement) {
                super.visitPyIfStatement(node)
                val attr = resolveEnvAttr(node) ?: return
                captureFunctions(document, (node.statementList?.statements ?: emptyArray()).toList(), attr, result)
                node.elsePart?.statementList?.let { elseList ->
                    captureFunctions(document, (elseList.statements ?: emptyArray()).toList(), REVERSED.getValue(attr), result)
                }
            }
        }
        pyFile.accept(visitor)
        return result
    }

    /** 条件必须是形如 `X.is_server` / `X.is_client` 的属性访问（pyast 检查 node.test.attr） */
    private fun resolveEnvAttr(node: PyIfStatement): String? {
        val raw = node.ifCondition?.text?.trim() ?: return null
        val text = raw.removeSurrounding("(", ")").trim()
        return CONDITION_REGEX.matchEntire(text)?.groupValues?.get(1)
    }

    private fun captureFunctions(
        document: Document,
        statements: List<PsiElement>,
        attr: String,
        result: MutableMap<Int, String>,
    ) {
        statements.forEach { st ->
            val func = st as? PyFunction ?: return@forEach
            val name = func.nameIdentifier ?: return@forEach
            val line = document.getLineNumber(name.textRange.startOffset)
            result[line] = attr
        }
    }
}
