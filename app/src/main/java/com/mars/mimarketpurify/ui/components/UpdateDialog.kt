package com.mars.mimarketpurify.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.mars.mimarketpurify.BuildConfig
import com.mars.mimarketpurify.R
import com.mars.mimarketpurify.util.UpdateCheckResult
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 更新可用弹窗（更新日志 + 下载安装流程）。
 *
 * 由关于页「检查更新」（手动）与启动时自动检查共用：自动检查发现新版本时直接弹出本窗口，
 * 不再只发一个 Toast。弹窗容器 / 文字颜色统一取 MiuixTheme，与模块其余界面保持一致
 * （Material3 AlertDialog 默认的 surfaceContainerHigh 是 Material 基线配色，会与 MiuiX 主题不符）。
 */
@Composable
fun UpdateDialogHost(
    activity: ComponentActivity,
    info: UpdateCheckResult.Available,
    onDismiss: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    var showNotes by remember(info) { mutableStateOf(true) }
    var downloading by remember(info) { mutableStateOf(false) }
    var downloadProgress by remember(info) { mutableStateOf(0f) }

    if (showNotes) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.surfaceContainer,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            title = { Text(text = stringResource(R.string.about_update_title), color = colors.onSurface) },
            text = {
                val sizeText = if (info.sizeBytes > 0) {
                    stringResource(R.string.about_update_size, info.sizeBytes / 1048576.0)
                } else ""
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.5f).dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    // 跨多个版本未更新时，顶部说明「由 vX 到 vY 共更新如下内容」；只差一个版本保持原样
                    val multiVersion = info.sections.size > 1
                    val updateFound = if (multiVersion) {
                        stringResource(
                            R.string.about_update_found_multi,
                            info.fromVersion.ifBlank { BuildConfig.VERSION_NAME },
                            info.versionName,
                        )
                    } else {
                        stringResource(R.string.about_update_found, info.versionName)
                    }
                    Text(
                        text = buildString {
                            append(updateFound)
                            if (sizeText.isNotEmpty()) append("\n$sizeText")
                        },
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                        lineHeight = (14 * 1.4).sp,
                    )
                    if (multiVersion) {
                        // 按版本从旧到新逐个展示更新日志，每个版本前加版本号小标题
                        info.sections.forEachIndexed { index, section ->
                            Spacer(Modifier.height(if (index == 0) 12.dp else 16.dp))
                            Text(
                                text = "v${section.versionName}",
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                            )
                            if (section.notes.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                ReleaseNotesView(
                                    notes = section.notes,
                                    onImageClick = { openLink(activity, it) },
                                )
                            }
                        }
                    } else if (info.notes.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        ReleaseNotesView(
                            notes = info.notes,
                            onImageClick = { openLink(activity, it) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showNotes = false
                    downloading = true
                    downloadProgress = 0f
                    startUpdateDownload(
                        activity = activity,
                        info = info,
                        onProgress = { d, t ->
                            activity.runOnUiThread {
                                downloadProgress = if (t > 0) (d.toFloat() / t).coerceIn(0f, 1f) else -1f
                            }
                        },
                        onDone = { file ->
                            activity.runOnUiThread {
                                downloading = false
                                installApk(activity, file)
                                onDismiss()
                            }
                        },
                        onError = { e ->
                            activity.runOnUiThread {
                                downloading = false
                                onDismiss()
                                Toast.makeText(
                                    activity,
                                    activity.getString(R.string.toast_download_fail, e.message ?: ""),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        },
                    )
                }) { Text(text = stringResource(R.string.about_download_install), color = colors.primary) }
            },
            dismissButton = {
                TextButton(onClick = {
                    onDismiss()
                    openLink(activity, info.releaseUrl)
                }) { Text(text = stringResource(R.string.about_go_release), color = colors.onSurfaceVariantSummary) }
            },
        )
    }

    if (downloading) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = colors.surfaceContainer,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            confirmButton = {},
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.about_downloading),
                        style = MiuixTheme.textStyles.body1,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(18.dp))
                    if (downloadProgress >= 0f) {
                        CircularProgressIndicator(progress = downloadProgress)
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = downloadProgress,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${(downloadProgress * 100).toInt()}%",
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary,
                        )
                    } else {
                        CircularProgressIndicator(progress = null)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.about_download_progress),
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                }
            },
        )
    }
}

private fun startUpdateDownload(
    activity: ComponentActivity,
    info: UpdateCheckResult.Available,
    onProgress: (downloaded: Long, total: Long) -> Unit,
    onDone: (File) -> Unit,
    onError: (Exception) -> Unit,
) {
    Thread {
        try {
            val dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: activity.cacheDir
            dir.mkdirs()
            val file = File(dir, info.apkName.ifBlank { "MiMarketPurify_update.apk" })
            downloadUpdateFile(info.apkUrl, file, onProgress)
            onDone(file)
        } catch (e: Exception) {
            onError(e)
        }
    }.start()
}

private fun downloadUpdateFile(
    url: String,
    dest: File,
    onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
) {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15_000
    conn.readTimeout = 15_000
    try {
        if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
        val total = conn.contentLengthLong.takeIf { it >= 0 } ?: 0L
        conn.inputStream.use { input ->
            FileOutputStream(dest).use { out ->
                val buf = ByteArray(8192)
                var read: Int
                var downloaded = 0L
                while (input.read(buf).also { read = it } != -1) {
                    out.write(buf, 0, read)
                    downloaded += read
                    onProgress(downloaded, total)
                }
            }
        }
    } finally {
        conn.disconnect()
    }
}

private fun installApk(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "com.mars.mimarketpurify.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.toast_install_fail), Toast.LENGTH_LONG).show()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/moonbai/MiMarketPurify/releases/latest"))) }
    }
}
