package com.mars.mimarketpurify.hooks.market

import android.util.Log
import com.mars.mimarketpurify.HookEnv
import com.mars.mimarketpurify.Settings
import com.mars.mimarketpurify.TAG
import com.mars.mimarketpurify.init.BaseHook
import io.github.kyuubiran.ezxhelper.core.finder.MethodFinder.`-Static`.methodFinder
import io.github.kyuubiran.ezxhelper.core.util.ClassUtil

/**
 * 升级/下载推荐的云控数据源总开关（4.132.10 新增的集中式广告开关）。
 *
 * `com.xiaomi.market.model.AdSwitch.getConfig(String)` 被以下方法统一调用：
 *  - `isUpdateListRecommendSupported` → `UpdateListFragment.loadRecommendList`
 *  - `isUpdateGridRecommendSupported` → `UpdateListFragment.tryInitGridRecommend`
 *  - `isUpdateHistoryListRecommendSupported` / `isUpdateHistoryGridRecommendSupported`
 *    → `UpdateHistoryFragmentPhone`
 *  - `isUpdateAppRelatedRecommendSupported` → `UpdateListFragment.loadRelatedApps`
 *  - `isDownloadRecommendSupported`
 *
 * 直接返回 false 可从数据源切断升级/下载相关推荐，复用现有「移除升级/下载推荐」开关；
 * 旧版本没有 AdSwitch 类，自动跳过。
 */
object AdSwitchHook : BaseHook() {

    override val prefKey: String = Settings.KEY_UPDATE_DL
    override val name: String get() = "升级/下载推荐数据源屏蔽"

    override fun init() {
        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.model.AdSwitch")
                .methodFinder()
                .filterByName("getConfig")
                .filterByParamCount(1)
                .forEach { it.hooked { false } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 AdSwitch，跳过（旧版）", null)
        }
    }
}
