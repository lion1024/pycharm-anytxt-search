package com.g66.envannotation

// 曾尝试的注册方式（2026.2 均不适用/不稳定）：
// - editorFactoryListener：EditorFactoryEvent 所在 editor.ui 模块为 Java 25 字节码，编译期不稳定
// - fileEditorManagerListener EP：不触发
// - ApplicationInitializedListener：类已移除
// 当前使用 EnvProjectActivity（ProjectActivity + FileDocumentManagerListener/fileOpened 消息总线订阅）。
