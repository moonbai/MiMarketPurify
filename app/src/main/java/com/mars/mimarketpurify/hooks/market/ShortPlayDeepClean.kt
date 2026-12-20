package com.mars.mimarketpurify.hooks.market

import android.util.Log
import android.view.LayoutInflater
import android.widget.FrameLayout
import com.mars.mimarketpurify.HookEnv
import com.mars.mimarketpurify.Settings
import com.mars.mimarketpurify.TAG
import com.mars.mimarketpurify.init.BaseHook
import io.github.kyuubiran.ezxhelper.core.finder.MethodFinder.`-Static`.methodFinder
import io.github.kyuubiran.ezxhelper.core.util.ClassUtil

/**
 * 短剧标签页的深层精简（4.132.10 起短剧底部标签对应 `NativeShortPlayFragment`）。
 *
 * 与 [TabDeepClean] 同一思路：隐藏的标签不仅不显示，还跳过其 Fragment 的 `onCreateView`，
 * 避免数据加载；共用「标签页深层精简」开关。用户显式保留了短剧标签时不拦截。
 * 旧版本没有该类时自动跳过。
 */
object ShortPlayDeepClean : BaseHook() {

    override val prefKey: String = Settings.KEY_TAB_DEEP_CLEAN
    override val name: String get() = "短剧标签页深层精简"

    /** 短剧标签在云控 / 旧版本中的 tag 形态 */
    private val shortPlayTags = setOf("native_market_shortplay", "xiaomishipin")

    private const val SHORT_PLAY_FRAGMENT =
        "com.xiaomi.market.business_ui.main.shortplay.NativeShortPlayFragment"

    override fun init() {
        val keptTabs = Settings.getKeptTabs()
        if (keptTabs.any { it in shortPlayTags }) return

        runCatching {
            ClassUtil.loadClass(SHORT_PLAY_FRAGMENT)
                .methodFinder()
                .filterByName("onCreateView")
                .forEach { m ->
                    m.hooked {
                        val inflater = args.getOrNull(0) as? LayoutInflater
                        val ctx = inflater?.context
                        if (ctx != null) {
                            FrameLayout(ctx)
                        } else {
                            proceed()
                        }
                    }
                }
        }.onFailure {
            HookEnv.base.log(Log.VERBOSE, TAG, "$name: $SHORT_PLAY_FRAGMENT.onCreateView 未找到（旧版）", null)
        }
    }
}
