package com.mars.mimarketpurify.hooks.market

import android.util.Log
import com.mars.mimarketpurify.HookEnv
import com.mars.mimarketpurify.Settings
import com.mars.mimarketpurify.TAG
import com.mars.mimarketpurify.init.BaseHook
import io.github.kyuubiran.ezxhelper.core.finder.MethodFinder.`-Static`.methodFinder
import io.github.kyuubiran.ezxhelper.core.util.ClassUtil

/**
 * 4.132.10 新版升级浮窗卡片（`UpdateFloatCardLayout` / `FloatMiniCardLayoutV3`）。
 *
 * 旧版是 `AppUpdateFloatCardLayout`（`FloatMiniCardLayoutV2`），由 [UpdateFloatCardBlocker] 处理；
 * 新版改为 `UpdateFloatCardLayout.startAdUpdateFloatCard` 触发（调用方：`UpdateAllViewController`、
 * `UpdateAppItem$1`）。复用现有「升级浮窗卡片」开关；旧版本没有该类时自动跳过。
 */
object UpdateFloatCardV3Blocker : BaseHook() {

    override val prefKey: String = Settings.KEY_UPDATE_FLOAT_CARD
    override val name: String get() = "升级浮窗卡片(V3)"

    override fun init() {
        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.ui.floatminicard.UpdateFloatCardLayout")
                .methodFinder()
                .filterByName("startAdUpdateFloatCard")
                .forEach { it.hooked { null } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 UpdateFloatCardLayout，跳过（旧版）", null)
        }

        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.ui.floatminicard.UpdateFloatCardLayout\$Companion")
                .methodFinder()
                .filterByName("startAdUpdateFloatCard")
                .forEach { it.hooked { null } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 UpdateFloatCardLayout\$Companion，跳过", null)
        }
    }
}
