package com.mars.mimarketpurify.apps

import com.mars.mimarketpurify.hooks.market.AntiSelfDestruct
import com.mars.mimarketpurify.hooks.market.BackgroundDownloadBlocker
import com.mars.mimarketpurify.hooks.market.ConfigBackupRestore
import com.mars.mimarketpurify.hooks.market.DetailAds
import com.mars.mimarketpurify.hooks.market.EnableSuperIsland
import com.mars.mimarketpurify.hooks.market.FloatingAdHook
import com.mars.mimarketpurify.hooks.market.HideSecurityView
import com.mars.mimarketpurify.hooks.market.HideUpdateAll
import com.mars.mimarketpurify.hooks.market.HideFruitEntry
import com.mars.mimarketpurify.hooks.market.HideAutoUpdateSwitch
import com.mars.mimarketpurify.hooks.market.HomeFeed
import com.mars.mimarketpurify.hooks.market.RankAds
import com.mars.mimarketpurify.hooks.market.MainTabAds
import com.mars.mimarketpurify.hooks.market.DetailExtras
import com.mars.mimarketpurify.hooks.market.EntranceAds
import com.mars.mimarketpurify.hooks.market.MineAdGroup
import com.mars.mimarketpurify.hooks.market.TabBadge
import com.mars.mimarketpurify.hooks.market.UpdateDialogBlock
import com.mars.mimarketpurify.hooks.market.MiscApply
import com.mars.mimarketpurify.hooks.market.RecommendSections
import com.mars.mimarketpurify.hooks.market.SearchAds
import com.mars.mimarketpurify.hooks.market.SplashAds
import com.mars.mimarketpurify.hooks.market.FloatingBottomBar
import com.mars.mimarketpurify.hooks.market.TabFilter
import com.mars.mimarketpurify.hooks.market.SubTabFilter
import com.mars.mimarketpurify.hooks.market.UpdateCardSkin
import com.mars.mimarketpurify.hooks.market.MinePageClean
import com.mars.mimarketpurify.hooks.market.UpdateCardUi
import com.mars.mimarketpurify.hooks.market.UpdateDownloadAds
import com.mars.mimarketpurify.hooks.market.ResourcesNotFoundGuard
import com.mars.mimarketpurify.hooks.market.UpdateTabEntry
import com.mars.mimarketpurify.hooks.market.AdBackFloatBlocker
import com.mars.mimarketpurify.hooks.market.HomePageDialogBlocker
import com.mars.mimarketpurify.hooks.market.PushFloatNotificationBlocker
import com.mars.mimarketpurify.hooks.market.UpdateFloatCardBlocker
import com.mars.mimarketpurify.hooks.market.TabDeepClean
import com.mars.mimarketpurify.hooks.market.LongPressJumpToPlugin
import com.mars.mimarketpurify.hooks.market.InstallRecommendBlocker
import com.mars.mimarketpurify.hooks.market.PredictiveBackHook
import com.mars.mimarketpurify.hooks.market.Miux4UpdateEntry
// import 区：
import com.mars.mimarketpurify.hooks.market.PurifyTabInjector
// 4.132.10 新版新增渠道（旧版本自动跳过）
import com.mars.mimarketpurify.hooks.market.AdSwitchHook
import com.mars.mimarketpurify.hooks.market.ActivePopBlocker
import com.mars.mimarketpurify.hooks.market.ReverseAdBlocker
import com.mars.mimarketpurify.hooks.market.ShortPlayDeepClean
import com.mars.mimarketpurify.hooks.market.TouchEntryBallBlocker
import com.mars.mimarketpurify.hooks.market.UpdateFloatCardV3Blocker
import com.mars.mimarketpurify.hooks.market.DeviceModelSpoof

import com.mars.mimarketpurify.init.AppPackage
import com.mars.mimarketpurify.init.AppRegister
import io.github.libxposed.api.XposedModuleInterface

object Market : AppRegister() {

    override val packageName: String
        get() = AppPackage.MARKET

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        autoInitHooks(
            param,
            SplashAds,
            MainTabAds,
            HomeFeed,
            SearchAds,
            UpdateDownloadAds,
            DetailAds,
            HideSecurityView,
            HideUpdateAll,
            HideAutoUpdateSwitch,
            HideFruitEntry,
            TabFilter,
            Miux4UpdateEntry,
// autoInitHooks 列表（Miux4UpdateEntry 后面）：
            PurifyTabInjector,
            FloatingBottomBar,
            SubTabFilter,
            RankAds,
            MinePageClean,
            UpdateCardSkin,
            UpdateCardUi,
            RecommendSections,
            TabBadge,
            EntranceAds,
            MineAdGroup,
            DetailExtras,
            UpdateDialogBlock,
            EnableSuperIsland,
            MiscApply,
            AntiSelfDestruct,
            UpdateTabEntry,
            ConfigBackupRestore,
            FloatingAdHook,
            ResourcesNotFoundGuard,
            AdBackFloatBlocker,
            HomePageDialogBlocker,
            PushFloatNotificationBlocker,
            UpdateFloatCardBlocker,
            BackgroundDownloadBlocker,
            TabDeepClean,
            LongPressJumpToPlugin,
            InstallRecommendBlocker,
            PredictiveBackHook,
            // 4.132.10 新版新增渠道（旧版本自动跳过）
            AdSwitchHook,
            ActivePopBlocker,
            ReverseAdBlocker,
            UpdateFloatCardV3Blocker,
            TouchEntryBallBlocker,
            ShortPlayDeepClean,
            // 机型伪装（默认关闭；仅在本进程生效）
            DeviceModelSpoof,
        )
    }
}
