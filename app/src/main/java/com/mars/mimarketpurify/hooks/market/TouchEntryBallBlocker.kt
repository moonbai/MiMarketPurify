package com.mars.mimarketpurify.hooks.market

import android.util.Log
import com.mars.mimarketpurify.HookEnv
import com.mars.mimarketpurify.Settings
import com.mars.mimarketpurify.TAG
import com.mars.mimarketpurify.init.BaseHook
import io.github.kyuubiran.ezxhelper.core.finder.MethodFinder.`-Static`.methodFinder
import io.github.kyuubiran.ezxhelper.core.util.ClassUtil

/**
 * 隐藏 4.132.10 新增的「触摸入口」云控悬浮球（`TouchEntryFloatingBallHelper`）。
 *
 * 云控按底部标签下发 `FloatingBallConfig`（图标），由 `TouchEntryFloatingBallHelper`
 * 在底栏上方挂一个悬浮球入口；`canShow` 通过后 `tryShowFloatingBall` / `showFloatingBall`
 * 才会挂载。这里在判定与展示两层都拦截。
 *
 * 旧版本无该类，runCatching 可选加载，缺失时静默跳过。
 */
object TouchEntryBallBlocker : BaseHook() {

    override val prefKey: String = Settings.KEY_TOUCH_BALL
    override val name: String get() = "触摸入口悬浮球"

    override fun init() {
        runCatching {
            ClassUtil.loadClass(
                "com.xiaomi.market.business_ui.touchentry.floatingball.TouchEntryFloatingBallHelper"
            ).apply {
                methodFinder()
                    .filterByName("canShow")
                    .filterByParamCount(2)
                    .forEach { it.hooked { false } }

                methodFinder()
                    .filterByName("tryShowFloatingBall")
                    .filterByParamCount(2)
                    .forEach { it.hooked { null } }

                methodFinder()
                    .filterByName("showFloatingBall")
                    .filterByParamCount(1)
                    .forEach { it.hooked { null } }
            }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 TouchEntryFloatingBallHelper，跳过（旧版）", null)
        }
    }
}
