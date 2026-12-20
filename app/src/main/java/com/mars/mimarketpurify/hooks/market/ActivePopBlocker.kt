package com.mars.mimarketpurify.hooks.market

import android.util.Log
import com.mars.mimarketpurify.HookEnv
import com.mars.mimarketpurify.Settings
import com.mars.mimarketpurify.TAG
import com.mars.mimarketpurify.init.BaseHook
import io.github.kyuubiran.ezxhelper.core.finder.MethodFinder.`-Static`.methodFinder
import io.github.kyuubiran.ezxhelper.core.util.ClassUtil

/**
 * 屏蔽 4.132.10 新增的活跃/退出弹窗推广（`business_ui.popup.active`）。
 *
 * 入口链路：
 *   `MarketTabActivity.isShowActivePopDialog()`
 *     → `ActivePopManager.showActiveDialog(context, listener)`
 *       → `ActivePopDialogFragment.Companion.showActivePopDialog(...)`
 *
 * 旧版本无这些类，runCatching 可选加载，缺失时静默跳过。
 */
object ActivePopBlocker : BaseHook() {

    override val prefKey: String = Settings.KEY_ACTIVE_POP
    override val name: String get() = "活跃弹窗推广"

    override fun init() {
        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.business_ui.popup.active.ActivePopManager").apply {
                methodFinder()
                    .filterByName("showActiveDialog")
                    .filterByParamCount(2)
                    .forEach { it.hooked { false } }

                methodFinder()
                    .filterByName("shouldShowActiveDialog")
                    .filterByParamCount(0)
                    .forEach { it.hooked { false } }
            }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 ActivePopManager，跳过（旧版）", null)
        }

        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.business_ui.popup.active.ActivePopDialogFragment\$Companion")
                .methodFinder()
                .filterByName("showActivePopDialog")
                .filterByParamCount(5)
                .forEach { it.hooked { null } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 ActivePopDialogFragment\$Companion，跳过", null)
        }
    }
}
