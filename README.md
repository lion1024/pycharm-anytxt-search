# G66 Env Annotation & AnyTXT Search (PyCharm 插件)

在函数定义行尾标注运行环境 `is_server` / `is_client`（绿色），并集成 VSCode 版 anytxt-everything-search 的外部搜索（AnyTXT 全文检索 / Everything 文件名检索）。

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
├── EnvInlayRenderer.kt         # 行尾绿色文字渲染
├── EnvAnnotationManager.kt     # 分析 + 叠加 inlay（单例，按 Editor 管理）
└── EnvStartupActivity.kt       # 项目打开 -> 轮询已打开编辑器（editor.ui 无关）

src/main/kotlin/com/g66/anytxtsearch/     # 外部搜索（AnyTXT / Everything）
├── AnyTxtSearchConfig.kt       # exe 路径持久化（PersistentStateComponent）
├── AnyTxtSearchConfigurable.kt # Settings → Tools → AnyTXT & Everything 搜索
├── ExternalSearcher.kt         # 取词 + 启动外部 GUI + 缺失/失败通知
└── AnyTxtSearchActions.kt      # 两个动作（Ctrl+Alt+A / Ctrl+Alt+E + 右键菜单）
```

## 外部搜索

选中编辑器文本（或弹输入框输入关键词）后启动外部 GUI：

| 引擎 | 快捷键 | 右键菜单 | 命令行 |
|---|---|---|---|
| AnyTXT 全文检索 | `Ctrl+Alt+A` | 用 AnyTXT 全文检索 | `ATGUI.exe /s "<关键词>"` |
| Everything 文件名检索 | `Ctrl+Alt+E` | 用 Everything 文件名检索 | `Everything.exe -search "<关键词>"` |

exe 路径在 `Settings → Tools → AnyTXT & Everything 搜索` 中配置（默认 `C:\Program Files\Anytxt Searcher\ATGUI.exe` 与 `C:\Program Files\Everything\Everything.exe`）；路径缺失或启动失败会弹通知，可直接跳转设置页。

## 已知限制

- 只在编辑器打开时计算一次，编辑后标注位置不自动刷新（重新打开/切换文件即刷新）
- 判定基于条件表达式文本匹配，`if (Env.is_server) and x` 等复合条件不识别（与 pyast 一致）
