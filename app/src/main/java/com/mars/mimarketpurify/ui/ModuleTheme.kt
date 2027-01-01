package com.mars.mimarketpurify.ui

import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.navigationevent.OnBackInvokedOverlayInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import androidx.navigationevent.findViewTreeNavigationEventDispatcherOwner
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.mars.mimarketpurify.isPredictiveBackEnabled
import com.mars.mimarketpurify.uiScaleValue
import com.mars.mimarketpurify.useDarkTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * 模块统一主题壳：在 [MiuixTheme] 之外，按 [uiScaleValue] 用 [LocalDensity] 缩放整页 Compose UI。
 *
 * - 明暗由 [useDarkTheme]（主题模式 + 系统）决定；
 * - 缩放只作用于本插件 Compose 页面（不触及目标 App），改动后 Activity 重建即生效。
 *
 * 各设置页用 [ModuleTheme] 取代原 `MiuixTheme(colors = if (dark) ...)`，
 * 以集中管理「主题 + 缩放」，避免散落重复。
 *
 * 同时在此统一安装三个宿主：
 *  - [ProvideSnackbarHost]：任意位置经 [LocalSnackbarHost] 弹提示，无需每页声明 [androidx.compose.material3.SnackbarHost]；
 *  - [LocalNavigationEventDispatcherOwner]：MiuiX 的 Window* 组件（如下拉单选 / 多选的
 *    WindowSpinnerPreference、各类 WindowDialog）在展开独立下拉窗时会读取该 CompositionLocal 并处理
 *    返回手势。本模块未使用 MiuiX 的 NavDisplay 导航容器，若不在此提供，点击展开即抛
 *    `IllegalStateException: No NavigationEventDispatcher was provided via LocalNavigationEventDispatcherOwner`。
 *    ComponentActivity 本身并不实现 NavigationEventDispatcherOwner，因此通常创建独立根 dispatcher，
 *    并通过 [OnBackInvokedOverlayInput] 把 Activity 的系统返回输入挂到该树上（见 overtime-miuix）；
 *  - Activity 级返回策略：预测返回开启时不注册消费型回调，把返回交给系统原生的跨 Activity
 *    预测动画（子页返回主页时可见下层主页跟手缩放 / 平移）；关闭时才注册无进度消费回调
 *    直接 finish，实现「瞬时返回」。
 */
@Composable
fun ModuleTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val dark = ctx.useDarkTheme()
    val scale = ctx.uiScaleValue()
    val base = LocalDensity.current
    // 解析视图树中已有的 NavigationEventDispatcherOwner（若外接宿主提供则链接到它），否则独立根 dispatcher。
    val view = LocalView.current
    val activityOwner = remember(view) { view.findViewTreeNavigationEventDispatcherOwner() }
    val navOwner = rememberNavigationEventDispatcherOwner(parent = activityOwner)
    // 将系统预测返回接入 navigationevent dispatcher 树，让 MiuiX 弹窗的 NavigationBackHandler
    // 优先拦截返回手势并关闭弹窗（OverlayInput 优先级 1000000，高于 Activity 默认返回 0）；
    // 仅当树中存在已启用的消费型 handler 时注册系统回调，弹窗关闭后自动注销，不干扰正常页面返回。
    val activity = ctx as? ComponentActivity
    val systemDispatcher = remember(activity) { activity?.onBackInvokedDispatcher }
    val dispatcher = navOwner.navigationEventDispatcher
    DisposableEffect(dispatcher, systemDispatcher) {
        val input = systemDispatcher?.let { OnBackInvokedOverlayInput(it) }
        if (input != null) dispatcher.addInput(input)
        onDispose { input?.let { dispatcher.removeInput(it) } }
    }
    // 预测性返回开关：开启时让系统原生跨 Activity 预测动画接管，不在 Activity 层消费返回；
    // 关闭时注册消费型回调直接 finish（无预览），使设置页开关真正生效。
    val predictiveBack = remember(ctx) { ctx.isPredictiveBackEnabled() }
    DisposableEffect(systemDispatcher, predictiveBack) {
        if (systemDispatcher != null && !predictiveBack) {
            val callback = OnBackInvokedCallback { activity?.finish() }
            systemDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
            onDispose { systemDispatcher.unregisterOnBackInvokedCallback(callback) }
        } else {
            onDispose {}
        }
    }
    CompositionLocalProvider(
        LocalDensity provides Density(base.density * scale, base.fontScale * scale),
        LocalNavigationEventDispatcherOwner provides navOwner,
    ) {
        MiuixTheme(colors = if (dark) darkColorScheme() else lightColorScheme()) {
            // 系统预测动画缩放窗口时会露出下层 Activity：窗口底色跟随当前主题，
            // 避免深色模式下从 styles.xml 的固定浅色 windowBackground 闪白。
            val bgColor = MiuixTheme.colorScheme.background
            val windowBackground = remember(bgColor) { ColorDrawable(bgColor.toArgb()) }
            val window = (view.context as? ComponentActivity)?.window
            SideEffect {
                if (window != null) window.setBackgroundDrawable(windowBackground)
            }
            // 统一安装 Snackbar 宿主：模块内任意页面经 LocalSnackbarHost 即可弹提示，
            // 无需每页手动声明 SnackbarHost（见 LocalSnackbarHost.kt）。
            ProvideSnackbarHost(content)
        }
    }
}
