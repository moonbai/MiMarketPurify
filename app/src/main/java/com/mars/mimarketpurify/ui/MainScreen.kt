package com.mars.mimarketpurify.ui

import android.app.Activity
import android.content.Context
import android.provider.Settings
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mars.mimarketpurify.App
import com.mars.mimarketpurify.FeatureRegistry
import com.mars.mimarketpurify.MainActivity
import com.mars.mimarketpurify.MiuiX
import com.mars.mimarketpurify.useDarkTheme
import com.mars.mimarketpurify.SearchActivity
import com.mars.mimarketpurify.SubSettingsActivity
import com.mars.mimarketpurify.util.FloatingTabBarDefaults
import com.mars.mimarketpurify.ui.components.SettingsSection
import com.mars.mimarketpurify.ui.components.SettingItem
import com.mars.mimarketpurify.ui.components.SwitchRow
import com.mars.mimarketpurify.ui.components.AboutGlassCard
import com.mars.mimarketpurify.ui.components.settingsClickable
import com.mars.mimarketpurify.R
import com.mars.mimarketpurify.util.MarketRestarter
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import io.github.libxposed.service.XposedService
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight
import top.yukonga.miuix.kmp.icon.basic.ArrowUpDown
import top.yukonga.miuix.kmp.icon.basic.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun restartMarket(context: Context) {
    MarketRestarter.restart(context)
}

@Composable
fun MainScreen(
    activity: MainActivity,
    showAboutButton: Boolean = false,
    onOpenAbout: () -> Unit = {},
) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val tick by activity.refreshSignal
    val masterOn = remember(tick) { mutableStateOf(activity.readLocal(com.mars.mimarketpurify.Settings.KEY_MASTER, true)) }
    val adSummary by remember(tick) { mutableStateOf(activity.countText(activity.adKeys)) }
    val tabsSummary by remember(tick) { mutableStateOf(activity.tabsText()) }
    val mineSummary by remember(tick) { mutableStateOf(activity.countText(activity.mineKeys)) }
    val miscSummary by remember(tick) { mutableStateOf(activity.countText(activity.miscKeys)) }

    var recommendEnabled by remember(tick) {
        mutableStateOf(activity.readLocal(com.mars.mimarketpurify.Settings.KEY_RECOMMENDATIONS_ENABLED, true))
    }
    val showRecommendations = masterOn.value && recommendEnabled

    // 进入页面时随机一次；取消 15 秒自动轮换，避免阅读 / 滚动时列表突然重排
    var recommendSeed by remember { mutableStateOf(System.currentTimeMillis()) }
    val recommendations = remember(recommendSeed) {
        FeatureRegistry.recommend(count = 3, seed = recommendSeed)
    }

    var service by remember { mutableStateOf<XposedService?>(App.mService) }
    DisposableEffect(Unit) {
        val listener = object : App.ServiceStateListener {
            override fun onServiceStateChanged(s: XposedService?) { service = s }
        }
        App.addServiceStateListener(listener, true)
        onDispose { App.removeServiceStateListener(listener) }
    }

    val backdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableStateOf(with(density) { 96.dp.roundToPx() }) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(top = headerHeightDp)
                .padding(horizontal = MiuiX.PAGE_H.dp, vertical = 6.dp)
                .padding(bottom = FloatingTabBarDefaults.Height + com.mars.mimarketpurify.Settings.floatingBarBottomMarginDp().dp),
        ) {
            MiuiXSearchBar(onClick = { context.startActivity(SearchActivity.intent(context)) })
            Spacer(Modifier.height(12.dp))

            StatusCard(service = service, night = activity.useDarkTheme())
            Spacer(Modifier.height(12.dp))

            SettingsSection {
                SwitchRow(title = stringResource(R.string.ui_master), summary = stringResource(R.string.ui_master_summary),
                    checked = masterOn.value, enabled = true) { on ->
                    masterOn.value = on; activity.writeRemote(com.mars.mimarketpurify.Settings.KEY_MASTER, on)
                }
            }

            if (showRecommendations) {
                Spacer(Modifier.height(12.dp))
                SettingsSection {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MiuiX.ROW_PAD_H.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.ui_recommend),
                            color = colors.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .settingsClickable { recommendSeed = System.currentTimeMillis() }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Basic.ArrowUpDown,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.ui_recommend_refresh),
                                fontSize = 12.sp,
                                color = colors.primary,
                            )
                        }
                    }
                    for (feature in recommendations) {
                        SettingItem(
                            headlineText = stringResource(feature.titleRes),
                            supportingText = stringResource(feature.summaryRes),
                            onClick = {
                                activity.startActivity(
                                    SubSettingsActivity.intent(activity, feature.page, feature.key)
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            SettingsSection(topLabel = stringResource(R.string.ui_interface_settings)) {
                SettingItem(headlineText = stringResource(FeatureRegistry.pageTitleRes[SubSettingsActivity.PAGE_ADS]!!), supportingText = adSummary,
                    onClick = { activity.openPage(SubSettingsActivity.PAGE_ADS) })
                SettingItem(headlineText = stringResource(FeatureRegistry.pageTitleRes[SubSettingsActivity.PAGE_TABS]!!), supportingText = tabsSummary,
                    onClick = { activity.openPage(SubSettingsActivity.PAGE_TABS) })
                SettingItem(headlineText = stringResource(FeatureRegistry.pageTitleRes[SubSettingsActivity.PAGE_MINE]!!), supportingText = mineSummary,
                    onClick = { activity.openPage(SubSettingsActivity.PAGE_MINE) })
                SettingItem(headlineText = stringResource(FeatureRegistry.pageTitleRes[SubSettingsActivity.PAGE_MISC]!!), supportingText = miscSummary,
                    onClick = { activity.openPage(SubSettingsActivity.PAGE_MISC) })
            }

            SettingsSection(topLabel = stringResource(R.string.ui_advanced)) {
                SwitchRow(title = stringResource(FeatureRegistry.titleRes(com.mars.mimarketpurify.Settings.KEY_ISLAND)), summary = stringResource(FeatureRegistry.summaryRes(com.mars.mimarketpurify.Settings.KEY_ISLAND)),
                    checked = activity.readLocal(com.mars.mimarketpurify.Settings.KEY_ISLAND, true),
                    enabled = masterOn.value) { activity.writeRemote(com.mars.mimarketpurify.Settings.KEY_ISLAND, it) }
                Spacer(Modifier.height(MiuiX.ROW_GAP.dp))
                SwitchRow(title = stringResource(FeatureRegistry.titleRes(com.mars.mimarketpurify.Settings.KEY_MISC)), summary = stringResource(FeatureRegistry.summaryRes(com.mars.mimarketpurify.Settings.KEY_MISC)),
                    checked = activity.readLocal(com.mars.mimarketpurify.Settings.KEY_MISC, true),
                    enabled = masterOn.value) { activity.writeRemote(com.mars.mimarketpurify.Settings.KEY_MISC, it) }
                Spacer(Modifier.height(MiuiX.ROW_GAP.dp))
                SwitchRow(title = stringResource(FeatureRegistry.titleRes(com.mars.mimarketpurify.Settings.KEY_UPDATE_DIALOG)), summary = stringResource(FeatureRegistry.summaryRes(com.mars.mimarketpurify.Settings.KEY_UPDATE_DIALOG)),
                    checked = activity.readLocal(com.mars.mimarketpurify.Settings.KEY_UPDATE_DIALOG, true),
                    enabled = masterOn.value) { activity.writeRemote(com.mars.mimarketpurify.Settings.KEY_UPDATE_DIALOG, it) }
                Spacer(Modifier.height(MiuiX.ROW_GAP.dp))
                SettingItem(
                    headlineText = stringResource(R.string.page_spoof),
                    supportingText = stringResource(R.string.ui_spoof_summary),
                    onClick = { activity.openPage(SubSettingsActivity.PAGE_SPOOF) },
                )
            }

            SettingsSection(topLabel = stringResource(R.string.ui_module)) {
                SettingItem(
                    headlineText = stringResource(FeatureRegistry.pageTitleRes[SubSettingsActivity.PAGE_THEME]!!),
                    supportingText = stringResource(R.string.ui_theme_group_summary),
                    onClick = { activity.openPage(SubSettingsActivity.PAGE_THEME) },
                )
                Spacer(Modifier.height(MiuiX.ROW_GAP.dp))
                SwitchRow(title = stringResource(R.string.ui_hide_icon), summary = stringResource(R.string.ui_hide_icon_summary),
                    checked = activity.isLauncherIconHidden(), enabled = true) { activity.applyHideIcon(it) }
                Spacer(Modifier.height(MiuiX.ROW_GAP.dp))
                SwitchRow(title = stringResource(FeatureRegistry.titleRes(com.mars.mimarketpurify.Settings.KEY_RANK_DEBUG)), summary = stringResource(FeatureRegistry.summaryRes(com.mars.mimarketpurify.Settings.KEY_RANK_DEBUG)),
                    checked = activity.readLocal(com.mars.mimarketpurify.Settings.KEY_RANK_DEBUG, false),
                    enabled = true) { activity.writeRemote(com.mars.mimarketpurify.Settings.KEY_RANK_DEBUG, it) }
            }

            Spacer(Modifier.height(MiuiX.ROW_GAP.dp))
            Text(text = stringResource(R.string.ui_tips),
                fontSize = MiuiX.MICRO.sp, color = colors.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 16.dp))
        }

        BlurHeader(
            activity = activity,
            backdrop = backdrop,
            onRestartMarket = { restartMarket(context) },
            onOpenAbout = onOpenAbout,
            showAboutButton = showAboutButton,
            onHeightChanged = { headerHeightPx = it },
        )
    }
}

@Composable
private fun BlurHeader(
    activity: MainActivity,
    backdrop: LayerBackdrop?,
    onRestartMarket: () -> Unit,
    onOpenAbout: () -> Unit = {},
    showAboutButton: Boolean = false,
    onHeightChanged: (Int) -> Unit = {},
) {
    val colors = MiuixTheme.colorScheme
    AboutGlassCard(
        backdrop = backdrop,
        shape = RoundedCornerShape(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { onHeightChanged(it.size.height) },
    ) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding()
            .padding(horizontal = MiuiX.PAGE_H.dp, vertical = MiuiX.PAGE_H.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Mi Market Purify", style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold, color = colors.onSurface)
                Text(text = stringResource(R.string.ui_app_subtitle), style = MiuixTheme.textStyles.body2,
                    color = colors.onSurfaceVariantSummary, modifier = Modifier.padding(top = 2.dp))
            }
            if (showAboutButton) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary.copy(alpha = 0.12f))
                        .settingsClickable { onOpenAbout() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = stringResource(R.string.ui_about), fontSize = 13.sp, color = colors.primary)
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        imageVector = MiuixIcons.Basic.ArrowRight,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.primary.copy(alpha = 0.12f))
                    .settingsClickable { onRestartMarket() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(text = stringResource(R.string.ui_restart_market), fontSize = 13.sp, color = colors.primary)
            }
        }
    }
}

@Composable
private fun MiuiXSearchBar(onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(MiuiX.CORNER_CONTAINER.dp))
        .background(colors.surfaceContainer).settingsClickable { onClick() }
        .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = MiuixIcons.Basic.Search,
            contentDescription = null,
            tint = colors.onSurfaceVariantSummary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(text = stringResource(R.string.ui_search_hint), style = MiuixTheme.textStyles.body1, color = colors.onSurfaceVariantSummary)
    }
}

@Composable
private fun StatusCard(service: XposedService?, night: Boolean) {
    val colors = MiuixTheme.colorScheme
    val titleText: String; val titleColor: Color; val bodyText: String; val bgColor: Color
    if (service == null) {
        titleText = stringResource(R.string.ui_module_inactive); titleColor = colors.onSurfaceVariantSummary
        bodyText = stringResource(R.string.ui_module_inactive_body)
        bgColor = Color(MiuiX.neutralSoft(night))
    } else {
        val remote = service.frameworkProperties and XposedService.PROP_CAP_REMOTE != 0L
        titleText = stringResource(R.string.ui_activated, service.frameworkName, service.frameworkVersion)
        titleColor = Color(MiuiX.STATE_ACTIVE)
        bodyText = if (remote) stringResource(R.string.ui_remote_supported) + "\n\n" + stringResource(R.string.ui_debug_version)
            else stringResource(R.string.ui_remote_unsupported)
        bgColor = Color(MiuiX.STATE_ACTIVE_SOFT)
    }
    Surface(
        shape = RoundedCornerShape(MiuiX.CORNER_CONTAINER.dp),
        color = bgColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MiuiX.CARD_PAD_H.dp, vertical = MiuiX.CARD_PAD_V.dp),
        ) {
            Text(text = titleText, style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Bold, color = titleColor)
            Text(text = bodyText, style = MiuixTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary,
                lineHeight = (MiuiX.ROW_SUMMARY * MiuiX.LINE_SPACING).sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
