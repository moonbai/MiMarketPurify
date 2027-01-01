package com.mars.mimarketpurify.util

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/**
 * 小米机型档案（数据驱动的机型伪装配置）。
 *
 * 只保存「机型恒量」：型号代码 / 设备代号 / 产品名 / 品牌 / 名称，
 * 来源为公开的机型汇总（见 assets/device_profiles.json 的 source 字段，
 * 由 tools/gen_device_profiles.py 从 KHwang9883/MobileModels 生成）。
 *
 * 版本相关的 release / build id / incremental **不落盘**：拼装 fingerprint 时
 * 动态引用当前系统的 [Build.VERSION.RELEASE] / [Build.ID] / [Build.VERSION.INCREMENTAL]，
 * 避免伪装出的 Android 版本与本机实际版本矛盾（也不硬编码系统版本号）。
 *
 * 参考开源实现：
 *  - FlyRenxing/xiaomi-market-spoof（Apache-2.0）：机型字段清单与 `ro.product.*` 映射方式；
 *  - imkamaran/HideMyDevice（MIT）：fingerprint 以当前系统版本动态拼装的做法。
 */
data class DeviceProfile(
    val id: String,
    val label: String,
    val marketname: String,
    val brand: String,
    val manufacturer: String,
    val model: String,
    val device: String,
    val product: String,
    /** SoC 平台代号；数据源未提供时为空，对应属性与 Build.BOARD 不覆盖 */
    val board: String = "",
    val platform: String = "",
) {

    /** 当前系统版本段动态拼装的 fingerprint：`brand/product/device:release/id/incremental:user/release-keys` */
    fun buildFingerprint(): String =
        "$brand/$product/$device:${Build.VERSION.RELEASE}/${Build.ID}/${Build.VERSION.INCREMENTAL}:user/release-keys"

    /**
     * 精确 key 的伪装表（`ro.product.*` 分区别名的后缀映射由 hook 侧补齐）。
     * 取值与 MIUI / HyperOS 真机的属性命名对齐：`ro.product.mod_device` 为 region 化的产品名。
     */
    fun exactProperties(): Map<String, String> = buildMap {
        put("ro.product.brand", brand)
        put("ro.product.manufacturer", manufacturer)
        put("ro.product.model", model)
        put("ro.product.device", device)
        put("ro.product.name", product)
        put("ro.product.mod_device", product)
        put("ro.product.marketname", marketname)
        put("ro.build.product", product)
        if (board.isNotBlank()) put("ro.product.board", board)
        if (platform.isNotBlank()) put("ro.board.platform", platform)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("marketname", marketname)
        put("brand", brand)
        put("manufacturer", manufacturer)
        put("model", model)
        put("device", device)
        put("product", product)
        if (board.isNotBlank()) put("board", board)
        if (platform.isNotBlank()) put("platform", platform)
    }

    companion object {
        /** 解析档案 JSON；[json] 为空或关键字段缺失时返回 null（调用方按「未配置」处理） */
        fun fromJson(json: String?): DeviceProfile? {
            if (json.isNullOrBlank()) return null
            return runCatching { fromJson(JSONObject(json)) }.getOrNull()
        }

        fun fromJson(obj: JSONObject): DeviceProfile? {
            val id = obj.optString("id").trim()
            val model = obj.optString("model").trim()
            val device = obj.optString("device").trim()
            if (id.isEmpty() || model.isEmpty() || device.isEmpty()) return null
            val brand = obj.optString("brand").ifBlank { "Xiaomi" }
            val label = obj.optString("label").ifBlank { model }
            return DeviceProfile(
                id = id,
                label = label,
                marketname = obj.optString("marketname").ifBlank { label },
                brand = brand,
                manufacturer = obj.optString("manufacturer").ifBlank { brand },
                model = model,
                device = device,
                product = obj.optString("product").ifBlank { device },
                board = obj.optString("board").trim(),
                platform = obj.optString("platform").trim(),
            )
        }
    }
}

/**
 * 机型档案目录：从模块 assets/device_profiles.json 动态加载（不写死在代码里，
 * 增删机型只改数据文件）。仅在模块自身 App 进程使用；hook 进程直接消费远程偏好里
 * 序列化好的档案 JSON。
 */
object DeviceProfileCatalog {

    private const val ASSET_NAME = "device_profiles.json"

    @Volatile
    private var cache: List<DeviceProfile>? = null

    fun load(context: Context): List<DeviceProfile> {
        cache?.let { return it }
        val loaded = runCatching {
            val text = context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
            val array: JSONArray = JSONObject(text).optJSONArray("profiles") ?: JSONArray()
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { DeviceProfile.fromJson(it) }
            }
        }.getOrDefault(emptyList())
        cache = loaded
        return loaded
    }
}
