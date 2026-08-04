# G66 Env Annotation (PyCharm 插件)

在函数定义行尾标注运行环境 `is_server` / `is_client`，效果对齐 VSCode 扩展 g66toolkit（python_decorations.ts）。

```python
def is_opened(self): # is_server
    return self._door_opened
```

## 判定规则

与 `g66toolkit/src/pyast.py` 一致：

- 函数定义在 `if Env.is_server:` 分支体内 → `# is_server`
- 函数定义在 `if Env.is_client:` 分支体内 → `# is_client`
- 对应 `else` 分支体内的函数 → 相反环境
- 只统计 `if` 的直接子级 `def`

生效范围：路径含 `/com/` 且不含 `cdata` / `const` / `gmcmd` 的 `.py` 文件。

## 性能设计

- 仅 **文件打开时** 后台分析一次，不随编辑重跑
- 纯 PSI 内存解析（不启动外部进程），单文件毫秒级
- 结果按文件缓存，editor 关闭即释放

## 构建

需要 JDK 17 + Gradle 8.x（或直接用 CI）。

```bash
gradle buildPlugin          # 产物: build/distributions/g66-env-annotation-1.0.0.zip
gradle runIde               # 启动沙箱 PyCharm 调试
```

本地无构建环境时，用 GitHub Actions：把本目录推成独立 Git 仓库，
`.github/workflows/build.yml` 会自动构建并上传 zip 到 Actions artifacts。

## 安装

PyCharm → `Settings → Plugins → ⚙️ → Install Plugin from Disk` → 选 zip。

## 目录

```
src/main/kotlin/com/g66/envannotation/
├── EnvAnalyzer.kt              # 环境判定（pyast.py 逻辑移植）
├── EnvInlayRenderer.kt         # 行尾灰色斜体文字渲染
├── EnvAnnotationManager.kt     # 分析 + 叠加 inlay（单例，按 Editor 管理）
└── EnvStartupActivity.kt       # 项目打开 -> 订阅 EditorManagerListener（editor.ui 无关）
```

## 已知限制

- 只在编辑器打开时计算一次，编辑后标注位置不自动刷新（重新打开/切换文件即刷新）
- 判定基于条件表达式文本匹配，`if (Env.is_server) and x` 等复合条件不识别（与 pyast 一致）
