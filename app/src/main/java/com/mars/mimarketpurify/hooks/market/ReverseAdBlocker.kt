package com.mars.mimarketpurify.hooks.market

import android.util.Log
import com.mars.mimarketpurify.HookEnv
import com.mars.mimarketpurify.Settings
import com.mars.mimarketpurify.TAG
import com.mars.mimarketpurify.init.BaseHook
import io.github.kyuubiran.ezxhelper.core.finder.MethodFinder.`-Static`.methodFinder
import io.github.kyuubiran.ezxhelper.core.util.ClassUtil

/**
 * 屏蔽应用商店 4.132.10 新增的 ReverseAd 静默场景广告链路（旧版本无此类，自动跳过）。
 *
 * 4.132.10 新增 `com.xiaomi.market.reverse_ad` 模块：
 *  - `ReverseAdScheduleService`（JobService）：定时调度；`Companion.schedule(J)` 负责排期；
 *  - `ReverseAdWakeUpService`：被 XMSF 绑定时唤醒（`onBind`）；
 *  - `ReverseAdWakeUpConfigManager`：判断是否支持唤醒（`isSupportWakeUp`）；
 *  - 广告落地页：`NativeReverseAdActivity` / `WebReverseAdActivity`（exported）。
 *
 * 兼容性：所有类均用 runCatching 可选加载，旧版本缺少这些类时静默跳过。
 */
object ReverseAdBlocker : BaseHook() {

    override val prefKey: String = Settings.KEY_REVERSE_AD
    override val name: String get() = "静默唤醒广告"

    override fun init() {
        // 1) 已排期的 JobService 不再执行（返回 false = 任务已结束，不再重排）
        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.reverse_ad.service.ReverseAdScheduleService")
                .methodFinder()
                .filterByName("onStartJob")
                .filterByParamCount(1)
                .forEach { it.hooked { false } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 ReverseAdScheduleService，跳过（旧版）", null)
        }

        // 2) 阻止新的排期
        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.reverse_ad.service.ReverseAdScheduleService\$Companion")
                .methodFinder()
                .filterByName("schedule")
                .filterByParamCount(1)
                .forEach { it.hooked { null } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 ReverseAdScheduleService\$Companion，跳过", null)
        }

        // 3) 阻止 XMSF 绑定唤醒服务（onBind 返回 null，不触发唤醒逻辑）
        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.reverse_ad.wakeup.ReverseAdWakeUpService")
                .methodFinder()
                .filterByName("onBind")
                .filterByParamCount(1)
                .forEach { it.hooked { null } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 ReverseAdWakeUpService，跳过", null)
        }

        // 4) 关闭唤醒能力判定
        runCatching {
            ClassUtil.loadClass("com.xiaomi.market.reverse_ad.wakeup.ReverseAdWakeUpConfigManager\$Companion")
                .methodFinder()
                .filterByName("isSupportWakeUp")
                .filterByParamCount(0)
                .forEach { it.hooked { false } }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: 无 ReverseAdWakeUpConfigManager\$Companion，跳过", null)
        }
    }
}
