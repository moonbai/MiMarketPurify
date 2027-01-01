package com.mars.mimarketpurify.hooks.market

import android.os.Build
import android.util.Log
import com.mars.mimarketpurify.HookEnv
import com.mars.mimarketpurify.Settings
import com.mars.mimarketpurify.TAG
import com.mars.mimarketpurify.init.BaseHook
import com.mars.mimarketpurify.util.DeviceProfile
import io.github.kyuubiran.ezxhelper.core.finder.MethodFinder.`-Static`.methodFinder
import io.github.kyuubiran.ezxhelper.core.util.ClassUtil
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/**
 * 小米机型伪装：仅在应用商店进程内，把商店看到的设备身份伪装成指定的小米机型，
 * 用于命中服务端按机型下发的灰度 / 云控配置。
 *
 * 参考开源实现（FlyRenxing/xiaomi-market-spoof、imkamaran/HideMyDevice）：
 *  - 改写 android.os.Build 的静态字段与 miui.os.Build 的镜像字段；
 *  - hook android.os.SystemProperties.get 的两个重载，按 key 白名单返回伪装值
 *    （精确 key + ro.product.* 末段后缀映射），未命中的 key 原样放行；
 *  - 版本相关字段（fingerprint / build id / incremental）不落盘，运行时从当前系统
 *    动态引用拼装，避免伪装出的版本与本机实际版本矛盾。
 *
 * 本功能默认关闭，仅作用于应用商店进程，不改系统全局属性；
 * 开关与所选机型在安装 hook 时读取，变更后需重启商店生效。
 */
object DeviceModelSpoof : BaseHook() {

    override val prefKey: String = Settings.KEY_MODEL_SPOOF
    override val defaultEnabled: Boolean = false

    override val name: String
        get() = "机型伪装"

    override fun init() {
        if (!enabled()) return

        val profile = DeviceProfile.fromJson(Settings.getString(Settings.KEY_MODEL_PROFILE))
            ?: run {
                HookEnv.base.log(Log.WARN, TAG, "[$name] 未选择机型档案，跳过", null)
                return
            }

        applyBuildFields(profile)
        hookSystemProperties(profile)
        HookEnv.base.log(
            Log.INFO, TAG,
            "[$name] 已伪装为 ${profile.label}（${profile.model} / ${profile.device}）",
            null
        )
    }

    // ═══════════════ Build 静态字段 ═══════════════

    private fun applyBuildFields(profile: DeviceProfile) {
        setStaticField(Build::class.java, "BRAND", profile.brand)
        setStaticField(Build::class.java, "MANUFACTURER", profile.manufacturer)
        setStaticField(Build::class.java, "MODEL", profile.model)
        setStaticField(Build::class.java, "DEVICE", profile.device)
        setStaticField(Build::class.java, "PRODUCT", profile.product)
        setStaticField(Build::class.java, "FINGERPRINT", profile.buildFingerprint())
        if (profile.board.isNotBlank()) setStaticField(Build::class.java, "BOARD", profile.board)

        // miui.os.Build 是小米系统类的镜像字段；纯 AOSP 上不存在，直接跳过
        runCatching {
            val miuiBuild = ClassUtil.loadClass("miui.os.Build")
            setStaticField(miuiBuild, "MODEL", profile.model)
            setStaticField(miuiBuild, "DEVICE", profile.device)
            setStaticField(miuiBuild, "PRODUCT", profile.product)
        }
    }

    private fun setStaticField(owner: Class<*>, name: String, value: String) {
        runCatching {
            val field = owner.getDeclaredField(name)
            field.isAccessible = true
            clearFinalFlag(field)
            field.set(null, value)
        }.onFailure {
            HookEnv.base.log(Log.WARN, TAG, "[$name] 改写 ${owner.simpleName}.$name 失败: ${it.message}", null)
        }
    }

    /**
     * ART 上 Field.set 对 static final 可能被拒：尽力清掉 accessFlags 里的 FINAL 位，
     * 拿不到该字段（不同 ART 实现差异）时忽略，交给 setAccessible 兜底。
     */
    private fun clearFinalFlag(field: Field) {
        runCatching {
            if (!Modifier.isFinal(field.modifiers)) return
            val accessFlags = Field::class.java.getDeclaredField("accessFlags")
            accessFlags.isAccessible = true
            accessFlags.setInt(field, field.modifiers and Modifier.FINAL.inv())
        }
    }

    // ═══════════════ SystemProperties ═══════════════

    private fun hookSystemProperties(profile: DeviceProfile) {
        val exact = profile.exactProperties()
        runCatching {
            ClassUtil.loadClass("android.os.SystemProperties")
                .methodFinder()
                .filterByName("get")
                .forEach { method ->
                    val params = method.parameterTypes
                    // 只处理 get(String) / get(String, String)，其它重载（getInt 等）不碰
                    if (params.isEmpty() || params[0] != String::class.java || params.size > 2) {
                        return@forEach
                    }
                    method.hooked {
                        val key = args.firstOrNull() as? String
                        val value = if (key != null) spoofedValue(key, exact, profile) else null
                        if (value != null) value else proceed()
                    }
                }
        }.onFailure {
            HookEnv.base.log(Log.WARN, TAG, "[$name] hook SystemProperties 失败: ${it.message}", null)
        }
    }

    /** 精确 key 优先；ro.product.* 分区别名（vendor/odm/system_ext…）按末段后缀映射 */
    private fun spoofedValue(
        key: String,
        exact: Map<String, String>,
        profile: DeviceProfile,
    ): String? {
        exact[key]?.let { return it }
        if (!key.startsWith("ro.product.")) return null
        return when (key.substring(key.lastIndexOf('.') + 1)) {
            "brand" -> profile.brand
            "manufacturer" -> profile.manufacturer
            "device" -> profile.device
            "name" -> profile.product
            "model" -> profile.model
            "marketname" -> profile.marketname
            else -> null
        }
    }
}
