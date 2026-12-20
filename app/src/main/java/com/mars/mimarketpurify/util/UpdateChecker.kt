package com.mars.mimarketpurify.util

import android.os.Build
import com.mars.mimarketpurify.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 检查更新：读取 GitHub Releases 列表（参考 AritxOnly/HyperModifier 的 UpdateChecker 实现）。
 *
 * 不只返回发布页网址，还会：
 *  - 解析 `assets[]` 拿到 APK 的 `browser_download_url`（直链、无签名 / 无时效 token），
 *    以便模块自身「检查更新」时直接下载安装；
 *  - 跨多版本时合并多个 Release 的说明（[UpdateCheckResult.Available.sections]，按版本从旧到新），
 *    例：本地 1.2.2、线上已到 1.2.4，则同时给出 1.2.3 / 1.2.4 两次的更新日志。
 *
 * 仅做版本比对、直链解析与结果上报；下载与安装由调用方（ui/components/UpdateDialog.kt）完成。
 */
sealed interface UpdateCheckResult {
    data class Available(
        /** 最新版本号（不含前导 v） */
        val versionName: String,
        val releaseUrl: String,
        /** APK 直链；为空表示解析不到可用包，调用方应退回「去发布页」 */
        val apkUrl: String = "",
        /** APK 文件名（用于落盘），可能为空 */
        val apkName: String = "",
        /** APK 字节数，0 表示未知 */
        val sizeBytes: Long = 0L,
        /** 最新版本的发布说明（markdown 原文，可能很长） */
        val notes: String = "",
        /** 本地当前版本（用于跨版本时展示「由 vX 到 vY」） */
        val fromVersion: String = "",
        /** 所有比本地新的版本说明，按版本号从旧到新排列（跨版本时展示多次更新日志） */
        val sections: List<UpdateSection> = emptyList(),
    ) : UpdateCheckResult

    data object Latest : UpdateCheckResult
    data object Unavailable : UpdateCheckResult
}

/** 单个新版本的更新说明 */
data class UpdateSection(val versionName: String, val notes: String)

object UpdateChecker {
    /** 发布列表：一次拿到多个 Release，便于跨版本时合并多份更新日志（/releases/latest 只有最新一份） */
    private const val RELEASES_URL =
        "https://api.github.com/repos/moonbai/MiMarketPurify/releases?per_page=100"

    fun check(): UpdateCheckResult = try {
        val connection = URL(RELEASES_URL).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "MiMarketPurify-UpdateChecker")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return UpdateCheckResult.Unavailable
            val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            val currentVersion = BuildConfig.VERSION_NAME
            val parsed = (0 until releases.length()).mapNotNull { index ->
                val obj = releases.optJSONObject(index) ?: return@mapNotNull null
                // 与 /releases/latest 行为保持一致：忽略草稿与预览版
                if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) {
                    return@mapNotNull null
                }
                val tag = obj.optString("tag_name").removePrefix("v")
                if (tag.isBlank()) return@mapNotNull null
                ReleaseInfo(
                    versionName = tag,
                    releaseUrl = obj.optString("html_url"),
                    notes = obj.optString("body", ""),
                    assets = obj.optJSONArray("assets") ?: JSONArray(),
                )
            }.distinctBy { it.versionName }

            // 只保留比本地新的版本，并按版本号从旧到新排序（GitHub 返回顺序是发布时间倒序）
            val newer = parsed
                .filter { compareVersions(it.versionName, currentVersion) > 0 }
                .sortedWith(Comparator { a, b -> compareVersions(a.versionName, b.versionName) })
            if (newer.isEmpty()) return UpdateCheckResult.Latest

            val latest = newer.last()
            val apkAsset = pickApkAsset(latest.assets)
            UpdateCheckResult.Available(
                versionName = latest.versionName,
                releaseUrl = latest.releaseUrl,
                apkUrl = apkAsset?.optString("browser_download_url").orEmpty(),
                apkName = apkAsset?.optString("name").orEmpty(),
                sizeBytes = apkAsset?.optLong("size", 0L) ?: 0L,
                notes = latest.notes,
                fromVersion = currentVersion,
                sections = newer.map { UpdateSection(it.versionName, it.notes) },
            )
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) {
        UpdateCheckResult.Unavailable
    }

    private data class ReleaseInfo(
        val versionName: String,
        val releaseUrl: String,
        val notes: String,
        val assets: JSONArray,
    )

    /**
     * 从发布资源里挑一个 APK：优先设备 ABI 精确匹配，其次按架构优先级
     * （arm64 > armeabi-v7a > x86_64 > x86），再退到 universal/all，最后取第一个 .apk。
     */
    private fun pickApkAsset(assets: JSONArray): JSONObject? {
        val preferredAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().lowercase()
        val apks = (0 until assets.length())
            .mapNotNull { assets.optJSONObject(it) }
            .filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null

        fun rank(o: JSONObject): Int {
            val n = o.optString("name").lowercase()
            if (preferredAbi.isNotEmpty() && n.contains(preferredAbi)) return 100
            return when {
                n.contains("arm64") -> 40
                n.contains("armeabi") || n.contains("v7a") -> 30
                n.contains("x86_64") || n.contains("x86-64") -> 20
                n.contains("x86") -> 10
                n.contains("universal") || n.contains("all") -> 5
                else -> 1
            }
        }
        return apks.maxByOrNull { rank(it) }
    }

    /** 比较常规数字版本段，忽略前导 v 与构建元数据。 */
    fun compareVersions(left: String, right: String): Int {
        val leftParts = numericSegments(left)
        val rightParts = numericSegments(right)
        for (index in 0 until maxOf(leftParts.size, rightParts.size)) {
            val difference = (leftParts.getOrElse(index) { 0 }).compareTo(
                rightParts.getOrElse(index) { 0 },
            )
            if (difference != 0) return difference
        }
        return 0
    }

    private fun numericSegments(value: String): List<Int> = value
        .removePrefix("v")
        .substringBefore('+')
        .substringBefore('-')
        .split('.')
        .mapNotNull(String::toIntOrNull)
}
