package com.g66.envannotation

// 曾尝试的注册方式（2026.2 不适用）：
// - ApplicationInitializedListener：类已被移除
// - fileEditorManagerListener EP：不生效
// 当前使用 EnvEditorFactoryListener（editorFactoryListener EP，验证可用）。
