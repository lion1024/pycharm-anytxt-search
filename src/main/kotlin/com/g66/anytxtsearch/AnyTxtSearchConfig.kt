package com.g66.anytxtsearch

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

/**
 * 外部搜索引擎可执行文件路径的持久化配置（应用级，机器维度）。
 * 默认路径与 VSCode 版 anytxt-everything-search 一致。
 */
@State(name = "AnyTxtSearchConfig", storages = [Storage("anytxtSearch.xml")])
class AnyTxtSearchConfig : PersistentStateComponent<AnyTxtSearchConfig.State> {

    data class State(
        var atguiPath: String = "C:\\Program Files\\Anytxt Searcher\\ATGUI.exe",
        var everythingPath: String = "C:\\Program Files\\Everything\\Everything.exe",
    )

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    companion object {
        fun getInstance(): AnyTxtSearchConfig =
            ApplicationManager.getApplication().getService(AnyTxtSearchConfig::class.java)
    }
}
